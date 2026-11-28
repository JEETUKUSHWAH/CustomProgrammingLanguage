package compiler.codegen;

import compiler.parsetree.Expression;
import compiler.parsetree.Program;
import compiler.parsetree.Statement;
import compiler.lexer.Token;
import compiler.semantic.DataType;
import compiler.semantic.SemanticAnalyzer;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Emits C++17 from a xecrom parsetree after validating it. */
public final class CppGenerator {
    private Map<Statement.Declaration, DataType> declarationTypes;
    private Map<Expression, DataType> expressionTypes;
    private final StringBuilder cpp = new StringBuilder();
    private int indent;

    public String generate(Program program) {
        SemanticAnalyzer analyzer = new SemanticAnalyzer();
        analyzer.analyze(program);
        declarationTypes = analyzer.declarationTypes();
        expressionTypes = analyzer.expressionTypes();
        cpp.setLength(0);
        indent = 0;
        line("#include <iostream>");
        line("#include <string>");
        line("");
        line("int main() {");
        indent++;
        for (Statement s : program.statements()) emit(s);
        line("return 0;");
        indent--;
        line("}");
        return cpp.toString();
    }

    private void line(String text) {
        cpp.append("    ".repeat(indent)).append(text).append('\n');
    }

    private void emit(Statement statement) {
        switch (statement) {
            case Statement.Declaration d -> line(declaration(d) + ";");
            case Statement.Assignment a -> line(assignment(a) + ";");
            case Statement.Output out -> {
                StringBuilder code = new StringBuilder("std::cout");
                for (Expression e : out.values()) code.append(" << ").append(expression(e));
                line(code + ";");
            }
            case Statement.Input in -> {
                StringBuilder code = new StringBuilder("std::cin");
                for (Token name : in.names()) code.append(" >> ").append(identifier(name));
                line(code + ";");
            }
            case Statement.Block b -> block("", b);
            case Statement.If i -> {
                block("if (" + expression(i.condition()) + ") ", i.thenBranch());
                if (i.elseBranch() != null) block("else ", i.elseBranch());
            }
            case Statement.While w -> block("while (" + expression(w.condition()) + ") ", w.body());
            case Statement.For f -> {
                String initial = switch (f.initializer()) {
                    case Statement.Declaration d -> declaration(d);
                    case Statement.Assignment a -> assignment(a);
                    default -> throw new IllegalArgumentException("Invalid for initializer");
                };
                block("for (" + initial + "; " + expression(f.condition()) + "; "
                        + assignment(f.update()) + ") ", f.body());
            }
            case Statement.Break b -> line("break;");
            case Statement.Continue c -> line("continue;");
            case Statement.Return r -> line("return " + (r.value() == null ? "0" : expression(r.value())) + ";");
        }
    }

    private void block(String header, Statement.Block block) {
        line(header + "{");
        indent++;
        for (Statement s : block.statements()) emit(s);
        indent--;
        line("}");
    }

    private String declaration(Statement.Declaration d) {
        String head = (d.constant() ? "const " : "")
                + cppType(declarationTypes.get(d)) + " " + identifier(d.name());
        // Value-initialize when there is no explicit initializer.
        return head + (d.initializer() == null ? "{}" : " = " + expression(d.initializer()));
    }

    private String assignment(Statement.Assignment a) {
        return identifier(a.name()) + " = " + expression(a.value());
    }

    private String cppType(DataType type) {
        return switch (type) {
            case INT -> "int";
            case LONG -> "long long";
            case FLOAT -> "float";
            case DOUBLE -> "double";
            case CHAR -> "char";
            case STRING -> "std::string";
            case BOOL -> "bool";
            case NULL -> throw new IllegalArgumentException("Null type is not supported");
        };
    }

    private String expression(Expression e) {
        return switch (e) {
            case Expression.Literal l -> literal(l);
            case Expression.Variable v -> identifier(v.name());
            case Expression.Unary u -> "(" + u.operator().lexeme() + " " + expression(u.operand()) + ")";
            case Expression.Binary b -> "(" + expression(b.left()) + " " + b.operator().lexeme()
                    + " " + expression(b.right()) + ")";
        };
    }

    private String identifier(Token token) {
        // Escape underscores to avoid reserved C++ double-underscore identifiers.
        String name = token.lexeme();
        return (name.startsWith("_") ? "xecrom_hidden" : "xecrom_v_")
                + name.replace("_", "_u");
    }

    private String literal(Expression.Literal literal) {
        Token token = literal.token();
        return switch (token.type()) {
            case NUMBER -> new BigInteger(token.lexeme()).toString()
                    + (expressionTypes.get(literal) == DataType.LONG ? "LL" : "");
            case FLOAT_LITERAL -> token.lexeme();
            case TRUE -> "true";
            case FALSE -> "false";
            case STRING_LITERAL -> {
                byte[] bytes = decode(token.lexeme()).getBytes(StandardCharsets.UTF_8);
                yield "std::string(\"" + quoteBytes(bytes) + "\", " + bytes.length + ")";
            }
            case CHAR_LITERAL -> {
                String value = decode(token.lexeme());
                if (value.length() != 1 || value.charAt(0) > 127)
                    throw new IllegalArgumentException("Code generation error at " + token.line() + ":"
                            + token.column() + ": akshar requires one ASCII character");
                yield "'" + quoteBytes(value.getBytes(StandardCharsets.US_ASCII)) + "'";
            }
            default -> throw new IllegalArgumentException("Unsupported literal: " + token.lexeme());
        };
    }

    private static String decode(String quoted) {
        StringBuilder out = new StringBuilder();
        for (int i = 1; i < quoted.length() - 1; i++) {
            char c = quoted.charAt(i);
            if (c == '\\') {
                c = switch (quoted.charAt(++i)) {
                    case 'n' -> '\n'; case 't' -> '\t'; case 'r' -> '\r';
                    case '\\' -> '\\'; case '\'' -> '\''; case '"' -> '"';
                    default -> throw new IllegalArgumentException("Invalid escape sequence");
                };
            }
            out.append(c);
        }
        return out.toString();
    }

    private static String quoteBytes(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) {
            int c = b & 255;
            // Three-digit octal escape avoids ambiguous adjacent digits in C++.
            if (c < 32 || c >= 127 || c == '\\' || c == '"' || c == '\'')
                out.append(String.format("\\%03o", c));
            else out.append((char)c);
        }
        return out.toString();
    }
}
