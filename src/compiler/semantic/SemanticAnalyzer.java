package compiler.semantic;

import compiler.parsetree.Expression;
import compiler.parsetree.Program;
import compiler.parsetree.Statement;
import compiler.lexer.Token;
import java.math.BigInteger;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Collections;
import static compiler.semantic.DataType.*;

public final class SemanticAnalyzer {
    private SymbolTable symbols;
    private int loopDepth;
    private final Map<Expression, DataType> expressionTypes = new IdentityHashMap<>();
    private final Map<Statement.Declaration, DataType> declarationTypes = new IdentityHashMap<>();

    public void analyze(Program program) {
        symbols = new SymbolTable();
        loopDepth = 0;
        expressionTypes.clear();
        declarationTypes.clear();
        for (Statement s : program.statements()) check(s);
    }
    public Map<Expression, DataType> expressionTypes() {
        return Collections.unmodifiableMap(new IdentityHashMap<>(expressionTypes));
    }
    public Map<Statement.Declaration, DataType> declarationTypes() {
        return Collections.unmodifiableMap(new IdentityHashMap<>(declarationTypes));
    }
    private void check(Statement statement) {
        switch (statement) {
            case Statement.Declaration d -> declaration(d);
            case Statement.Assignment a -> {
                Symbol s = writable(a.name());
                requireAssignable(s.type(), typeOf(a.value()), a.name());
            }
            case Statement.Output out -> {
                for (Expression e : out.values()) {
                    if (typeOf(e) == NULL) throw error(location(e), "'khali' cannot be printed in this version");
                }
            }
            case Statement.Input in -> {
                for (Token name : in.names()) writable(name);
            }
            case Statement.Block b -> block(b);
            case Statement.If i -> {
                requireBoolean(i.condition());
                block(i.thenBranch());
                if (i.elseBranch() != null) block(i.elseBranch());
            }
            case Statement.While w -> {
                requireBoolean(w.condition());
                loopDepth++;
                try { block(w.body()); } finally { loopDepth--; }
            }
            case Statement.For f -> {
                symbols.enterScope();
                try {
                    check(f.initializer());
                    requireBoolean(f.condition());
                    check(f.update());
                    loopDepth++;
                    try { block(f.body()); } finally { loopDepth--; }
                } finally { symbols.exitScope(); }
            }
            case Statement.Break b -> {
                if (loopDepth == 0) throw error(b.keyword(), "'rukja' is only allowed inside a loop");
            }
            case Statement.Continue c -> {
                if (loopDepth == 0) throw error(c.keyword(), "'jari_rakh' is only allowed inside a loop");
            }
            case Statement.Return r -> {
                if (r.value() != null && typeOf(r.value()) != INT)
                    throw error(r.keyword(), "'bapas_kar' requires an ank exit code or no value");
            }
        }
    }
    private void block(Statement.Block block) {
        symbols.enterScope();
        try { for (Statement s : block.statements()) check(s); }
        finally { symbols.exitScope(); }
    }
    private void declaration(Statement.Declaration d) {
        if (symbols.lookup(d.name().lexeme()) != null)
            throw error(d.name(), "Duplicate declaration: " + d.name().lexeme());
        DataType initial = d.initializer() == null ? null : typeOf(d.initializer());
        DataType type = switch (d.type().type()) {
            case INT -> INT; case LONG -> LONG; case FLOAT -> FLOAT; case DOUBLE -> DOUBLE;
            case CHAR -> CHAR; case STRING -> STRING; case BOOL -> BOOL;
            case LET -> {
                if (initial == null || initial == NULL)
                    throw error(d.name(), "'maan_le' requires a non-null initializer");
                yield initial;
            }
            default -> throw error(d.type(), "Unsupported declaration type");
        };
        if (d.constant() && initial == null) throw error(d.name(), "Constant requires an initializer");
        if (initial != null) requireAssignable(type, initial, d.name());
        symbols.declare(new Symbol(d.name(), type, d.constant()));
        declarationTypes.put(d, type);
    }
    private Symbol resolve(Token name) {
        Symbol s = symbols.lookup(name.lexeme());
        if (s == null) throw error(name, "Undefined variable: " + name.lexeme());
        return s;
    }
    private Symbol writable(Token name) {
        Symbol s = resolve(name);
        if (s.constant()) throw error(name, "Cannot modify constant: " + name.lexeme());
        return s;
    }
    private void requireAssignable(DataType target, DataType source, Token at) {
        if (!target.accepts(source)) throw error(at, "Type mismatch: cannot assign " + source + " to " + target);
    }
    private void requireBoolean(Expression e) {
        if (typeOf(e) != BOOL) throw error(location(e), "Condition must be BOOL");
    }
    private DataType typeOf(Expression expression) {
        DataType result = switch (expression) {
            case Expression.Literal l -> literal(l.token());
            case Expression.Variable v -> resolve(v.name()).type();
            case Expression.Unary u -> {
                DataType operand = typeOf(u.operand());
                yield switch (u.operator().type()) {
                    case NOT -> {
                        if (operand != BOOL) throw error(u.operator(), "'!' requires BOOL");
                        yield BOOL;
                    }
                    case PLUS, MINUS -> {
                        if (!operand.isNumeric()) throw error(u.operator(), "Unary operator requires a number");
                        yield operand;
                    }
                    default -> throw error(u.operator(), "Unknown unary operator");
                };
            }
            case Expression.Binary b -> binary(b);
        };
        expressionTypes.put(expression, result);
        return result;
    }
    private DataType literal(Token token) {
        return switch (token.type()) {
            case NUMBER -> {
                BigInteger n = new BigInteger(token.lexeme());
                if (n.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0)
                    throw error(token, "Integer literal exceeds signed 64-bit range");
                yield n.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) <= 0 ? INT : LONG;
            }
            case FLOAT_LITERAL -> {
                if (!Double.isFinite(Double.parseDouble(token.lexeme()))) throw error(token, "Decimal literal out of range");
                yield DOUBLE;
            }
            case CHAR_LITERAL -> CHAR;
            case STRING_LITERAL -> STRING;
            case TRUE, FALSE -> BOOL;
            case NULL -> NULL;
            default -> throw error(token, "Unknown literal");
        };
    }
    private DataType binary(Expression.Binary b) {
        DataType a = typeOf(b.left()), c = typeOf(b.right());
        Token op = b.operator();
        return switch (op.type()) {
            case PLUS -> {
                if (a == STRING && c == STRING) yield STRING;
                yield numeric(a, c, op);
            }
            case MINUS, STAR, SLASH -> numeric(a, c, op);
            case MODULO -> {
                if (!a.isIntegral() || !c.isIntegral()) throw error(op, "'%' requires integers");
                yield DataType.promote(a, c);
            }
            case LESS, LESS_EQUAL, GREATER, GREATER_EQUAL -> {
                if (!(a.isNumeric() && c.isNumeric()) && !(a == c && (a == STRING || a == CHAR)))
                    throw error(op, "Incompatible comparison operands");
                yield BOOL;
            }
            case EQUAL_EQUAL, NOT_EQUAL -> {
                if (!(a.isNumeric() && c.isNumeric()) && !(a == c && a != NULL))
                    throw error(op, "Incompatible equality operands");
                yield BOOL;
            }
            case AND, OR -> {
                if (a != BOOL || c != BOOL) throw error(op, "Logical operators require BOOL operands");
                yield BOOL;
            }
            default -> throw error(op, "Unknown binary operator");
        };
    }
    private DataType numeric(DataType a, DataType b, Token op) {
        if (!a.isNumeric() || !b.isNumeric()) throw error(op, "Operator '" + op.lexeme() + "' requires numeric operands");
        return DataType.promote(a, b);
    }
    private Token location(Expression e) {
        return switch (e) {
            case Expression.Literal l -> l.token();
            case Expression.Variable v -> v.name();
            case Expression.Unary u -> u.operator();
            case Expression.Binary b -> b.operator();
        };
    }
    private IllegalArgumentException error(Token token, String message) {
        return new IllegalArgumentException("Semantic error at " + token.line() + ":" + token.column() + ": " + message);
    }
}
