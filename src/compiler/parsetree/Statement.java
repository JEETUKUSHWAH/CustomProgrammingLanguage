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

    record Block(List<Statement> statements)
            implements Statement {
        public Block {
            statements = List.copyOf(statements);
        }
    }

    record If(
            Expression condition,
            Block thenBranch,
            Block elseBranch
    ) implements Statement {}

    record While(
            Expression condition,
            Block body
    ) implements Statement {}

    record For(
            Statement initializer,
            Expression condition,
            Assignment update,
            Block body
    ) implements Statement {}

    record Break(Token keyword)
            implements Statement {}

    record Continue(Token keyword)
            implements Statement {}

    record Return(Token keyword, Expression value)
            implements Statement {}

}
