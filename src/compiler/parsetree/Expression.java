package compiler.parsetree;

import compiler.lexer.Token;

public sealed interface Expression {

    record Literal(Token token)
            implements Expression {}

    record Variable(Token name)
            implements Expression {}

    record Binary(
            Expression left,
            Token operator,
            Expression right
    ) implements Expression {}

    record Unary(
            Token operator,
            Expression operand
    ) implements Expression {}
}
