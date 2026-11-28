package compiler.interpreter;

import compiler.parsetree.*;
import compiler.lexer.*;
import compiler.semantic.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import static compiler.semantic.DataType.*;

/** Executes a semantically checked AST. No process creation or host API access. */
final class Interpreter {
    static final int LIMIT = 1_048_576;
    private static final long STEP_LIMIT = 5_000_000;
    private final Map<Expression, DataType> types;
    private final Map<Statement.Declaration, DataType> declarations;
    private final Environment env = new Environment();
    private final String input;
    private int inputPos, outputBytes;
    private final StringBuilder output = new StringBuilder();
    private final long started = System.nanoTime(), timeoutMillis;
    private long steps, stringAllocationBytes;
    private enum Flow { NORMAL, BREAK, CONTINUE }
    private static final class Return extends RuntimeException {
        final int code;
        Return(int code) { super(null, null, false, false); this.code = code; }
    }
    Interpreter(SemanticAnalyzer analyzer, String input, long timeoutMillis) {
        types = analyzer.expressionTypes(); declarations = analyzer.declarationTypes();
        this.input = input; this.timeoutMillis = timeoutMillis;
    }
    String output() { return output.toString(); }
    int execute(Program program) {
        try { sequence(program.statements()); return 0; }
        catch (Return r) { return r.code; }
    }
    private void tick() {
        if (Thread.currentThread().isInterrupted()) throw new InterpreterException("Execution interrupted");
        if ((System.nanoTime() - started) / 1_000_000 >= timeoutMillis)
            throw new InterpreterException("Process timed out after " + timeoutMillis + " ms");
        if (++steps > STEP_LIMIT) throw new InterpreterException("Execution step limit exceeded (possible infinite loop)");
    }
    private Flow sequence(List<Statement> statements) {
        for (Statement s : statements) { Flow f = statement(s); if (f != Flow.NORMAL) return f; }
        return Flow.NORMAL;
    }
    private Flow block(Statement.Block b) {
        env.enter(); try { return sequence(b.statements()); } finally { env.leave(); }
    }
    private Flow statement(Statement s) {
        tick();
        switch (s) {
            case Statement.Declaration d -> {
                DataType t = declarations.get(d);
                Object v = d.initializer() == null ? defaultValue(t) : convert(t, eval(d.initializer()));
                env.declare(d.name(), t, d.constant(), v);
            }
            case Statement.Assignment a -> {
                var slot = env.get(a.name()); slot.set(a.name(), convert(slot.type, eval(a.value())));
            }
            case Statement.Output o -> { for (Expression e : o.values()) append(format(eval(e))); }
            case Statement.Input i -> { for (Token name : i.names()) { tick(); var slot = env.get(name); slot.set(name, read(name, slot.type)); } }
            case Statement.Block b -> { return block(b); }
            case Statement.If i -> {
                if ((Boolean)eval(i.condition())) return block(i.thenBranch());
                if (i.elseBranch() != null) return block(i.elseBranch());
            }
            case Statement.While w -> {
                while ((Boolean)eval(w.condition())) { if (block(w.body()) == Flow.BREAK) break; }
            }
            case Statement.For f -> {
                env.enter();
                try {
                    statement(f.initializer());
                    while ((Boolean)eval(f.condition())) {
                        if (block(f.body()) == Flow.BREAK) break;
                        statement(f.update()); // also after continue
                    }
                } finally { env.leave(); }
            }
            case Statement.Break b -> { return Flow.BREAK; }
            case Statement.Continue c -> { return Flow.CONTINUE; }
            case Statement.Return r -> { throw new Return(r.value() == null ? 0 : (Integer)eval(r.value())); }
        }
        return Flow.NORMAL;
    }
    private static Object defaultValue(DataType t) {
        return switch(t) {
            case INT -> 0; case LONG -> 0L; case FLOAT -> 0f; case DOUBLE -> 0d;
            case CHAR -> '\0'; case STRING -> ""; case BOOL -> false;
            case NULL -> throw new InterpreterException("Unsupported null value");
        };
    }
    private static Object convert(DataType t, Object v) {
        return switch(t) {
            case INT -> ((Number)v).intValue(); case LONG -> ((Number)v).longValue();
            case FLOAT -> finite(((Number)v).floatValue()); case DOUBLE -> finite(((Number)v).doubleValue());
            default -> v;
        };
    }
    private static float finite(float v) { if (!Float.isFinite(v)) throw new InterpreterException("Floating-point overflow or invalid result"); return v; }
    private static double finite(double v) { if (!Double.isFinite(v)) throw new InterpreterException("Floating-point overflow or invalid result"); return v; }
    private Object eval(Expression e) {
        tick();
        return switch(e) {
            case Expression.Literal l -> literal(l.token(), types.get(e));
            case Expression.Variable v -> env.get(v.name()).value;
            case Expression.Unary u -> unary(u);
            case Expression.Binary b -> binary(b);
        };
    }
    private static Object literal(Token t, DataType type) {
        return switch(t.type()) {
            case NUMBER -> { if (type == INT) yield Integer.parseInt(t.lexeme()); yield Long.parseLong(t.lexeme()); }
            case FLOAT_LITERAL -> Double.parseDouble(t.lexeme());
            case TRUE -> true; case FALSE -> false;
            case STRING_LITERAL -> decode(t.lexeme());
            case CHAR_LITERAL -> {
                String v = decode(t.lexeme());
                if (v.length() != 1 || v.charAt(0) > 127) throw new InterpreterException(t, "akshar requires one ASCII character");
                yield v.charAt(0);
            }
            default -> throw new InterpreterException(t, "Unsupported literal");
        };
    }
    private static String decode(String q) {
        StringBuilder b = new StringBuilder();
        for (int i = 1; i < q.length()-1; i++) {
            char c = q.charAt(i);
            if(c == '\\') c = switch(q.charAt(++i)) {
                case 'n' -> '\n'; case 'r' -> '\r'; case 't' -> '\t';
                case '\\' -> '\\'; case '\'' -> '\''; case '"' -> '"';
                default -> throw new InterpreterException("Invalid escape sequence");
            };
            b.append(c);
        }
        return b.toString();
    }
    private Object unary(Expression.Unary u) {
        Object v = eval(u.operand());
        if (u.operator().type() == TokenType.NOT) return !(Boolean)v;
        if (u.operator().type() == TokenType.PLUS) return v;
        try {
            return switch(types.get(u)) {
                case INT -> Math.negateExact((Integer)v); case LONG -> Math.negateExact((Long)v);
                case FLOAT -> -(Float)v; case DOUBLE -> -(Double)v;
                default -> throw new InterpreterException(u.operator(), "Invalid unary operation");
            };
        } catch (ArithmeticException e) { throw new InterpreterException(u.operator(), "Integer overflow"); }
    }
    private Object binary(Expression.Binary b) {
        Object a = eval(b.left()); Token op = b.operator();
        if (op.type() == TokenType.AND) return (Boolean)a && (Boolean)eval(b.right());
        if (op.type() == TokenType.OR) return (Boolean)a || (Boolean)eval(b.right());
        Object c = eval(b.right());
        DataType left = types.get(b.left()), right = types.get(b.right());
        if (op.type() == TokenType.PLUS && left == STRING) {
            String x = (String)a, y = (String)c;
            if (x.length() + (long)y.length() > LIMIT || utf8(x) + (long)utf8(y) > LIMIT)
                throw new InterpreterException(op, "String size limit exceeded");
            stringAllocationBytes += 2L * (x.length() + y.length());
            if (stringAllocationBytes > 64L * LIMIT)
                throw new InterpreterException(op, "String allocation budget exceeded");
            return x + y;
        }
        boolean numeric = left.isNumeric() && right.isNumeric();
        DataType t = numeric ? DataType.promote(left,right) : left;
        return switch(op.type()) {
            case EQUAL_EQUAL, NOT_EQUAL, LESS, LESS_EQUAL, GREATER, GREATER_EQUAL -> {
                int cmp = compare(t,a,c);
                yield switch(op.type()) {
                    case EQUAL_EQUAL -> cmp == 0; case NOT_EQUAL -> cmp != 0;
                    case LESS -> cmp < 0; case LESS_EQUAL -> cmp <= 0;
                    case GREATER -> cmp > 0; case GREATER_EQUAL -> cmp >= 0;
                    default -> throw new AssertionError();
                };
            }
            default -> arithmetic(t, (Number)a, (Number)c, op);
        };
    }
    private static int compare(DataType t,Object a,Object b) {
        return switch(t) {
            case INT, LONG -> Long.compare(((Number)a).longValue(),((Number)b).longValue());
            case FLOAT -> { float x=((Number)a).floatValue(),y=((Number)b).floatValue(); yield x == y ? 0 : Float.compare(x,y); }
            case DOUBLE -> { double x=((Number)a).doubleValue(),y=((Number)b).doubleValue(); yield x == y ? 0 : Double.compare(x,y); }
            case CHAR -> Character.compare((Character)a,(Character)b);
            case BOOL -> Boolean.compare((Boolean)a,(Boolean)b);
            case STRING -> Arrays.compareUnsigned(((String)a).getBytes(StandardCharsets.UTF_8),((String)b).getBytes(StandardCharsets.UTF_8));
            default -> throw new InterpreterException("Invalid comparison");
        };
    }
    private static Object arithmetic(DataType t,Number a,Number b,Token op) {
        var k = op.type();
        try {
            if (t.isIntegral()) {
                long x=a.longValue(), y=b.longValue();
                if ((k == TokenType.SLASH || k == TokenType.MODULO) && y == 0) throw new InterpreterException(op,"Division by zero");
                if ((k == TokenType.SLASH || k == TokenType.MODULO) && x == Long.MIN_VALUE && y == -1) throw new ArithmeticException();
                long z = switch(k) {
                    case PLUS -> Math.addExact(x,y); case MINUS -> Math.subtractExact(x,y); case STAR -> Math.multiplyExact(x,y);
                    case SLASH -> x/y; case MODULO -> x%y; default -> throw new AssertionError();
                };
                if (t == INT) return Math.toIntExact(z); return z;
            }
            if (t == FLOAT) {
                float x=a.floatValue(),y=b.floatValue();
                if (k == TokenType.SLASH && y == 0) throw new InterpreterException(op,"Division by zero");
                return finite(switch(k) { case PLUS -> x+y; case MINUS -> x-y; case STAR -> x*y; case SLASH -> x/y; default -> throw new AssertionError(); });
            }
            double x=a.doubleValue(),y=b.doubleValue();
            if (k == TokenType.SLASH && y == 0) throw new InterpreterException(op,"Division by zero");
            return finite(switch(k) { case PLUS -> x+y; case MINUS -> x-y; case STAR -> x*y; case SLASH -> x/y; default -> throw new AssertionError(); });
        } catch (ArithmeticException e) { throw new InterpreterException(op,"Integer overflow"); }
    }
    private Object read(Token name,DataType type) {
        while(inputPos < input.length() && Character.isWhitespace(input.charAt(inputPos))) inputPos++;
        if(inputPos == input.length()) throw new InterpreterException(name,"Missing input for " + name.lexeme());
        if(type == CHAR) {
            char c=input.charAt(inputPos++);
            if(c > 127) throw new InterpreterException(name,"akshar requires one ASCII character");
            return c;
        }
        int start=inputPos;
        while(inputPos < input.length() && !Character.isWhitespace(input.charAt(inputPos))) inputPos++;
        String text=input.substring(start,inputPos);
        try {
            return switch(type) {
                case INT -> Integer.parseInt(text); case LONG -> Long.parseLong(text);
                case FLOAT -> { if (!decimal(text)) throw new NumberFormatException(); yield finite(Float.parseFloat(text)); }
                case DOUBLE -> { if (!decimal(text)) throw new NumberFormatException(); yield finite(Double.parseDouble(text)); }
                case STRING -> text;
                case BOOL -> { if(text.equals("1") || text.equals("sahi")) yield true; if(text.equals("0") || text.equals("galat")) yield false; throw new NumberFormatException(); }
                default -> throw new NumberFormatException();
            };
        } catch (NumberFormatException | InterpreterException e) { throw new InterpreterException(name,"Invalid input for " + name.lexeme() + " (expected " + type + ")"); }
    }
    private static boolean decimal(String s) { return s.matches("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?"); }
    private static int utf8(String s) { return s.getBytes(StandardCharsets.UTF_8).length; }
    private void append(String s) {
        int n=utf8(s);
        if(outputBytes + (long)n > LIMIT) throw new InterpreterException("Output limit exceeded (1 MiB)");
        output.append(s); outputBytes+=n;
    }
    private static String format(Object v) {
        if(v instanceof Boolean b) return b ? "1" : "0";
        if(v instanceof Float || v instanceof Double) {
            // C++ defaultfloat uses six significant digits; strip Java Formatter's trailing zeros.
            String s=String.format(Locale.ROOT,"%.6g",((Number)v).doubleValue());
            int e=s.indexOf('e'); String mantissa=e<0?s:s.substring(0,e);
            if(mantissa.contains(".")) { mantissa=mantissa.replaceFirst("0+$", "").replaceFirst("\\.$", ""); }
            return mantissa + (e<0?"":s.substring(e));
        }
        return String.valueOf(v);
    }
}
