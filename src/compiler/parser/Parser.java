package compiler.parser;

import compiler.parsetree.*;
import compiler.lexer.*;
import java.util.ArrayList;
import java.util.List;
import static compiler.lexer.TokenType.*;

public class Parser {
    private final List<Token> tokens;
    private int current;

    public Parser(List<Token> tokens) {
        this.tokens = List.copyOf(tokens);
        if (tokens.isEmpty() || tokens.getLast().type() != EOF)
            throw new IllegalArgumentException("Token list must end with EOF");
    }

    public Program parse() {
        current = 0;
        skipNewlines();
        consume(START, "Expected 'shuru'");
        consume(NEWLINE, "Expected newline after 'shuru'");
        skipNewlines();
        List<Statement> statements = new ArrayList<>();
        while (!check(END) && !check(EOF)) {
            statements.add(statement());
            consume(NEWLINE, "Expected newline after statement");
            skipNewlines();
        }
        consume(END, "Expected 'ant'");
        skipNewlines();
        consume(EOF, "Unexpected code after 'ant'");
        return new Program(statements);
    }

    private Statement statement() {
        if (match(IF)) return ifStatement();
        if (match(WHILE)) return whileStatement();
        if (match(FOR)) return forStatement();
        if (match(BREAK)) return new Statement.Break(previous());
        if (match(CONTINUE)) return new Statement.Continue(previous());
        if (match(RETURN)) {
            Token keyword = previous();
            return new Statement.Return(
                    keyword,
                    check(NEWLINE) ? null : expression()
            );
        }
        if (match(CONST)) return declaration(true);
        if (isType(peek().type()) || check(LET)) return declaration(false);
        if (match(PRINT)) {
            List<Expression> values = new ArrayList<>();
            consume(OUTPUT_OP, "Expected '@' after 'chap_de'");
            do { values.add(expression()); } while (match(OUTPUT_OP));
            return new Statement.Output(values);
        }
        if (match(INPUT)) {
            List<Token> names = new ArrayList<>();
            consume(INPUT_OP, "Expected '$' after 'value_le'");
            do { names.add(consume(IDENTIFIER, "Expected input variable")); } while (match(INPUT_OP));
            return new Statement.Input(names);
        }
        if (match(IDENTIFIER)) {
            return assignment(previous());
        }
        throw error(peek(), "Expected a statement");
    }

    private Statement.Assignment assignment(Token name) {
        consume(EQUAL, "Expected '=' after variable name");
        return new Statement.Assignment(name, expression());
    }

    private Statement.Block block() {
        consume(LEFT_BRACE, "Expected '->'");
        consume(NEWLINE, "Expected newline after '->'");
        skipNewlines();
        List<Statement> statements = new ArrayList<>();
        while (!check(RIGHT_BRACE) && !check(END) && !check(EOF)) {
            statements.add(statement());
            consume(NEWLINE, "Expected newline after statement");
            skipNewlines();
        }
        consume(RIGHT_BRACE, "Expected '<-' to close block");
        return new Statement.Block(statements);
    }

    private Expression condition() {
        consume(LEFT_PAREN, "Expected '('");
        Expression value = expression();
        consume(RIGHT_PAREN, "Expected ')'");
        return value;
    }

    private Statement.If ifStatement() {
        Expression test = condition();
        Statement.Block thenBranch = block();
        Statement.Block elseBranch = null;
        // Look for an optional else across blank lines. Restore the
        // cursor if there is no else, preserving the statement newline.
        int afterThen = current;
        skipNewlines();
        if (match(ELSE)) elseBranch = block();
        else current = afterThen;
        return new Statement.If(test, thenBranch, elseBranch);
    }

    private Statement.While whileStatement() {
        return new Statement.While(condition(), block());
    }

    private Statement.For forStatement() {
        consume(LEFT_PAREN, "Expected '(' after 'iske_liye'");
        Statement initializer;
        if (isType(peek().type()) || check(LET)) {
            initializer = declaration(false);
        } else {
            initializer = assignment(consume(IDENTIFIER, "Expected loop initializer"));
        }
        consume(COMMA, "Expected ',' after loop initializer");
        Expression test = expression();
        consume(COMMA, "Expected ',' after loop condition");
        Statement.Assignment update = assignment(consume(IDENTIFIER, "Expected loop update variable"));
        consume(RIGHT_PAREN, "Expected ')' after loop update");
        return new Statement.For(initializer, test, update, block());
    }

    private Statement declaration(boolean constant) {
        if (!isType(peek().type()) && !check(LET))
            throw error(peek(), "Expected a data type or 'maan_le'");
        Token type = advance();
        Token name = consume(IDENTIFIER, "Expected variable name");
        Expression initializer = null;
        if (match(EQUAL)) initializer = expression();
        else if (constant || type.type() == LET)
            throw error(peek(), "Initializer required for constant or inferred variable");
        return new Statement.Declaration(type, name, initializer, constant);
    }

    private boolean isType(TokenType type) {
        return switch (type) {
            case INT, FLOAT, CHAR, STRING, DOUBLE, LONG, BOOL -> true;
            default -> false;
        };
    }

    private Expression expression() { return or(); }
    private Expression or() {
        Expression expr = and();
        while (match(OR)) { Token op = previous(); expr = new Expression.Binary(expr, op, and()); }
        return expr;
    }
    private Expression and() {
        Expression expr = equality();
        while (match(AND)) { Token op = previous(); expr = new Expression.Binary(expr, op, equality()); }
        return expr;
    }
    private Expression equality() {
        Expression expr = comparison();
        while (match(EQUAL_EQUAL, NOT_EQUAL)) { Token op = previous(); expr = new Expression.Binary(expr, op, comparison()); }
        return expr;
    }
    private Expression comparison() {
        Expression expr = term();
        while (match(LESS, LESS_EQUAL, GREATER, GREATER_EQUAL)) { Token op = previous(); expr = new Expression.Binary(expr, op, term()); }
        return expr;
    }
    private Expression term() {
        Expression expr = factor();
        while (match(PLUS, MINUS)) { Token op = previous(); expr = new Expression.Binary(expr, op, factor()); }
        return expr;
    }
    private Expression factor() {
        Expression expr = unary();
        while (match(STAR, SLASH, MODULO)) { Token op = previous(); expr = new Expression.Binary(expr, op, unary()); }
        return expr;
    }
    private Expression unary() {
        if (match(MINUS, PLUS, NOT)) { Token op = previous(); return new Expression.Unary(op, unary()); }
        return primary();
    }
    private Expression primary() {
        if (match(NUMBER, FLOAT_LITERAL, STRING_LITERAL, CHAR_LITERAL, TRUE, FALSE, NULL))
            return new Expression.Literal(previous());
        if (match(IDENTIFIER)) return new Expression.Variable(previous());
        if (match(LEFT_PAREN)) {
            Expression expr = expression();
            consume(RIGHT_PAREN, "Expected ')'");
            return expr;
        }
        throw error(peek(), "Expected expression");
    }

    private void skipNewlines() { while (match(NEWLINE)) {} }
    private Token peek() { return tokens.get(current); }
    private Token previous() { return tokens.get(current - 1); }
    private boolean check(TokenType type) { return peek().type() == type; }
    private Token advance() { Token token = peek(); if (!check(EOF)) current++; return token; }
    private boolean match(TokenType... types) {
        for (TokenType type : types) if (check(type)) { advance(); return true; }
        return false;
    }
    private Token consume(TokenType type, String message) {
        if (check(type)) return advance();
        throw error(peek(), message);
    }
    private IllegalArgumentException error(Token token, String message) {
        return new IllegalArgumentException("Parser error at " + token.line() + ":" + token.column() + ": " + message);
    }
}
