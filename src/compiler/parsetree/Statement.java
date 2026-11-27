package compiler.parsetree;

import compiler.lexer.Token;
import java.util.List;

public sealed interface Statement {

    record Declaration(
            Token type,
            Token name,
            Expression initializer,
            boolean constant
    ) implements Statement {}

    record Assignment(
            Token name,
            Expression value
    ) implements Statement {}

    record Output(
            List<Expression> values
    ) implements Statement {}

    record Input(
            List<Token> names
    ) implements Statement {}
}
