package compiler.lexer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static compiler.lexer.TokenType.*;

public class Lexer {
    private final String source;
    private final List<Token> tokens = new ArrayList<>();
    private int start, current;
    private int line = 1, column = 1;
    private int startLine, startColumn;

    private static final Map<String, TokenType> KEYWORDS = Map.ofEntries(
            Map.entry("shuru", START), Map.entry("ant", END),
            Map.entry("ank", INT), Map.entry("point_me", FLOAT),
            Map.entry("akshar", CHAR), Map.entry("sabdh", STRING),
            Map.entry("bda_ank", DOUBLE), Map.entry("lamba_ank", LONG),
            Map.entry("khali", NULL), Map.entry("ek_saman", CONST),
            Map.entry("maan_le", LET), Map.entry("agar", IF),
            Map.entry("nahi_to", ELSE), Map.entry("jab_tak", WHILE),
            Map.entry("iske_liye", FOR), Map.entry("rukja", BREAK),
            Map.entry("sabke_liye", PUBLIC), Map.entry("surakshit", PROTECTED),
            Map.entry("gupt", PRIVATE), Map.entry("chap_de", PRINT),
            Map.entry("value_le", INPUT), Map.entry("bool", BOOL),
            Map.entry("jari_rakh", CONTINUE),
            Map.entry("sahi", TRUE),
            Map.entry("galat", FALSE), Map.entry("bapas_kar", RETURN)
    );

    public Lexer(String source) {
        this.source = source.replace("\r\n", "\n").replace('\r', '\n');
    }

    public List<Token> tokenize() {
        tokens.clear();
        current = 0;
        line = column = 1;
        while (!atEnd()) {
            start = current;
            startLine = line;
            startColumn = column;
            scanToken();
        }
        tokens.add(new Token(EOF, "", line, column));
        return List.copyOf(tokens);
    }

    private void scanToken() {
        char c = advance();
        switch (c) {
            case ' ', '\t' -> { }
            case '\n' -> add(NEWLINE);
            case '(' -> add(LEFT_PAREN);
            case ')' -> add(RIGHT_PAREN);
            case ',' -> add(COMMA);
            case '@' -> add(OUTPUT_OP);
            case '$' -> add(INPUT_OP);
            case '+' -> add(PLUS);
            case '-' -> add(match('>') ? LEFT_BRACE : MINUS);
            case '*' -> add(STAR);
            case '%' -> add(MODULO);
            case '=' -> add(match('=') ? EQUAL_EQUAL : EQUAL);
            case '!' -> add(match('=') ? NOT_EQUAL : NOT);
            case '<' -> {
                if (match('-')) add(RIGHT_BRACE);
                else if (match('=')) add(LESS_EQUAL);
                else add(LESS);
            }
            case '>' -> add(match('=') ? GREATER_EQUAL : GREATER);
            case '&' -> {
                if (!match('&')) throw error("Expected '&&'");
                add(AND);
            }
            case '|' -> {
                if (!match('|')) throw error("Expected '||'");
                add(OR);
            }
            case '/' -> {
                if (match('/')) {
                    while (!atEnd() && peek() != '\n') advance();
                } else add(SLASH);
            }
            case '"' -> string();
            case '\'' -> character();
            case ';' -> throw error("Use a newline instead of ';'");
            case '{', '}' -> throw error("Use '->' and '<-' instead of braces");
            default -> {
                if (isDigit(c)) number();
                else if (isLetter(c)) identifier();
                else throw error("Unexpected character: " + c);
            }
        }
    }

    private void identifier() {
        while (isLetter(peek()) || isDigit(peek())) advance();
        String word = source.substring(start, current);
        add(KEYWORDS.getOrDefault(word, IDENTIFIER));
    }

    private void number() {
        while (isDigit(peek())) advance();
        if (peek() == '.' && isDigit(peekNext())) {
            advance();
            while (isDigit(peek())) advance();
            add(FLOAT_LITERAL);
        } else add(NUMBER);
    }

    private void string() {
        while (!atEnd() && peek() != '"') {
            if (peek() == '\n') throw error("Unterminated string");
            if (advance() == '\\') escape();
        }
        if (atEnd()) throw error("Unterminated string");
        advance();
        add(STRING_LITERAL);
    }

    private void character() {
        if (atEnd() || peek() == '\n' || peek() == '\'')
            throw error("Expected one character");
        if (advance() == '\\') escape();
        if (!match('\'')) throw error("Expected closing single quote");
        add(CHAR_LITERAL);
    }

    private void escape() {
        if (atEnd() || "ntr\\\"'".indexOf(peek()) < 0)
            throw error("Invalid escape sequence");
        advance();
    }

    private boolean atEnd() { return current >= source.length(); }
    private char peek() { return atEnd() ? '\0' : source.charAt(current); }
    private char peekNext() {
        return current + 1 >= source.length() ? '\0' : source.charAt(current + 1);
    }
    private char advance() {
        char c = source.charAt(current++);
        if (c == '\n') { line++; column = 1; }
        else column++;
        return c;
    }
    private boolean match(char expected) {
        if (atEnd() || peek() != expected) return false;
        advance();
        return true;
    }
    private boolean isDigit(char c) { return c >= '0' && c <= '9'; }
    private boolean isLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_';
    }
    private void add(TokenType type) {
        tokens.add(new Token(type, source.substring(start, current), startLine, startColumn));
    }
    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException("Lexer error at " + startLine + ":" + startColumn + ": " + message);
    }
}
