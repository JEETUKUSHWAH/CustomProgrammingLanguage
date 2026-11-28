package compiler.codegen;

import compiler.lexer.Lexer;
import compiler.parser.Parser;
import java.nio.file.Files;
import java.nio.file.Path;

public final class GenerateCppDemo {
    public static void main(String[] args) throws Exception {
        Path input = Path.of(args.length == 0 ? "examples/codegen_demo.xecrom" : args[0]);
        Path output = Path.of(args.length < 2 ? "build/main.cpp" : args[1]);
        String source = Files.readString(input);
        var program = new Parser(new Lexer(source).tokenize()).parse();
        String cpp = new CppGenerator().generate(program);
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, cpp);
        System.out.println(cpp);
        System.out.println("Generated: " + output.toAbsolutePath());
    }
}
