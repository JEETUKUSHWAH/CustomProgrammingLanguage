package compiler.lexer;

public record Token(
        TokenType type,
        String lexeme,
        int line,
        int column
) {
    @Override
    public String toString() {
        return String.format(
                "%-16s %-18s %d:%d",
                type,
                lexeme.replace("\n", "\\n"),
                line,
                column
        );
    }
}
