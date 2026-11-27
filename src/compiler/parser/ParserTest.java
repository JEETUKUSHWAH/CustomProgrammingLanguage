package compiler.parser;

import compiler.parsetree.*;
import compiler.lexer.Lexer;
import compiler.lexer.TokenType;

public class ParserTest {
    public static void main(String[] args) {
        Program program = parse("""
            shuru
                ank x = 10 + 20 * 3
                chap_de @ "Result: " @ x
            ant
            """);
        program.statements().forEach(System.out::println);
        check(program.statements().size() == 2);
        var declaration = (Statement.Declaration) program.statements().getFirst();
        var sum = (Expression.Binary) declaration.initializer();
        check(sum.operator().type() == TokenType.PLUS);
        check(((Expression.Binary) sum.right()).operator().type() == TokenType.STAR);
        check(((Statement.Output) program.statements().get(1)).values().size() == 2);
        check(parse("shuru\nank x\nvalue_le $ x\nx = -2\nant").statements().size() == 3);
        check(parse("\nshuru\n\nek_saman ank MAX = 100\nmaan_le a = (1 + 2) * 3\nant\n").statements().size() == 2);
        check(parse("shuru\n// comment\nant").statements().isEmpty());
        invalid("ank x = 1\nant", "Expected 'shuru'");
        invalid("shuru\nank = 1\nant", "Expected variable name");
        invalid("shuru\nchap_de @ (2 + 3\nant", "Expected ')'");
        invalid("shuru\nank x = 1", "Expected newline");
        invalid("shuru\nank x = 1\n", "Expected 'ant'");
        invalid("shuru\nmaan_le x\nant", "Initializer required");
        invalid("shuru\nant\nank x = 2", "Unexpected code after 'ant'");
        System.out.println("All 14 parser checks passed.");
    }
    private static Program parse(String source) { return new Parser(new Lexer(source).tokenize()).parse(); }
    private static void check(boolean condition) { if (!condition) throw new AssertionError("Parser check failed"); }
    private static void invalid(String source, String expected) {
        try { parse(source); } catch (IllegalArgumentException e) {
            check(e.getMessage().contains(expected)); return;
        }
        throw new AssertionError("Expected error: " + expected);
    }
}
