package compiler.lexer;

import java.util.List;
import static compiler.lexer.TokenType.*;

public class LexerTest {
    public static void main(String[] args) {
        String source = """
            shuru
            ank x = 10
            agar (x >= 5) ->
                chap_de @ "Namaste" @ x
            <-
            ant
            """;
        new Lexer(source).tokenize().forEach(System.out::println);
        check("-> <- - < <= > >=", LEFT_BRACE, RIGHT_BRACE, MINUS, LESS, LESS_EQUAL, GREATER, GREATER_EQUAL, EOF);
        check("ank x = 10\r\n// comment\r\nchap_de @ x", INT, IDENTIFIER, EQUAL, NUMBER, NEWLINE, NEWLINE, PRINT, OUTPUT_OP, IDENTIFIER, EOF);
        check("point_me a = 3.14\nakshar c = 'A'\nchap_de @ \"a\\n\"", FLOAT, IDENTIFIER, EQUAL, FLOAT_LITERAL, NEWLINE, CHAR, IDENTIFIER, EQUAL, CHAR_LITERAL, NEWLINE, PRINT, OUTPUT_OP, STRING_LITERAL, EOF);
        check("value_le $ x\nx < -5", INPUT, INPUT_OP, IDENTIFIER, NEWLINE, IDENTIFIER, LESS, MINUS, NUMBER, EOF);
        check("shuru ant ank point_me akshar sabdh bda_ank lamba_ank khali ek_saman maan_le agar nahi_to jab_tak iske_liye rukja jari_rakh bapas_kar sabke_liye surakshit gupt chap_de value_le bool sahi galat", START, END, INT, FLOAT, CHAR, STRING, DOUBLE, LONG, NULL, CONST, LET, IF, ELSE, WHILE, FOR, BREAK, CONTINUE, RETURN, PUBLIC, PROTECTED, PRIVATE, PRINT, INPUT, BOOL, TRUE, FALSE, EOF);
        reject("ank x = 1;", "newline");
        reject("{", "instead of braces");
        reject("'ab'", "closing single quote");
        reject("\"oops", "Unterminated string");
        reject("\"\\q\"", "Invalid escape");
        reject("&", "Expected '&&'");
        var tokens = new Lexer("ank x = 10\n").tokenize();
        if (tokens.get(3).column() != 9 || tokens.get(4).column() != 11 || tokens.get(5).line() != 2) throw new AssertionError("Wrong source positions");
        System.out.println("All 12 lexer checks passed.");
    }
    private static void check(String source, TokenType... expected) {
        var actual = new Lexer(source).tokenize().stream().map(Token::type).toList();
        if (!actual.equals(List.of(expected))) throw new AssertionError(actual.toString());
    }
    private static void reject(String source, String expected) {
        try { new Lexer(source).tokenize(); }
        catch (IllegalArgumentException e) {
            if (e.getMessage().contains(expected)) return;
            throw new AssertionError(e);
        }
        throw new AssertionError("Expected error for " + source);
    }
}
