package compiler.interpreter;

import compiler.*;
import compiler.parsetree.Program;
import compiler.lexer.Lexer;
import compiler.parser.Parser;
import compiler.semantic.SemanticAnalyzer;
import static compiler.CompilationResult.Stage;
import java.nio.charset.StandardCharsets;

/** IDE-compatible interpreter facade. Never invokes G++ or launches a process. */
public final class XecromInterpreter implements CompilerService {
    private final long timeoutMillis;
    public XecromInterpreter() { this(5_000); }
    public XecromInterpreter(long timeoutMillis) {
        if (timeoutMillis <= 0) throw new IllegalArgumentException("Timeout must be positive");
        this.timeoutMillis=timeoutMillis;
    }
    @Override public String compileAndRun(String source) { return compileAndRun(source, ""); }
    @Override public String compileAndRun(String source,String input) { return run(source,input).consoleText(); }
    public CompilationResult run(String source,String input) {
        Interpreter interpreter=null;
        Stage stage=Stage.ANALYSIS;
        try {
            if(source==null) throw new IllegalArgumentException("Missing source code");
            if(input==null) input="";
            if(source.length()>Interpreter.LIMIT || source.getBytes(StandardCharsets.UTF_8).length>Interpreter.LIMIT)
                throw new IllegalArgumentException("Source size limit exceeded (1 MiB)");
            if(input.length()>Interpreter.LIMIT || input.getBytes(StandardCharsets.UTF_8).length>Interpreter.LIMIT)
                throw new IllegalArgumentException("Input size limit exceeded (1 MiB)");
            Program p=new Parser(new Lexer(source).tokenize()).parse();
            SemanticAnalyzer analyzer=new SemanticAnalyzer(); analyzer.analyze(p);
            // Validate even unreachable char literals, without generating C++.
            for (var e : analyzer.expressionTypes().keySet()) {
                if (e instanceof compiler.parsetree.Expression.Literal l
                        && l.token().type() == compiler.lexer.TokenType.CHAR_LITERAL
                        && l.token().lexeme().charAt(1) > 127)
                    throw new IllegalArgumentException("Analysis error at " + l.token().line()
                            + ":" + l.token().column() + ": akshar requires one ASCII character");
            }
            stage=Stage.EXECUTION;
            interpreter=new Interpreter(analyzer,input,timeoutMillis);
            int code=interpreter.execute(p);
            return new CompilationResult(code==0?Stage.SUCCESS:stage,interpreter.output(),code==0?"":"Process exited with code " + code,code,"");
        } catch(IllegalArgumentException | InterpreterException e) {
            return new CompilationResult(stage,interpreter==null?"":interpreter.output(),e.getMessage(),null,"");
        } catch(StackOverflowError e) {
            return new CompilationResult(stage,interpreter==null?"":interpreter.output(),"Program nesting or expression depth exceeds supported limit",null,"");
        }
    }
}
