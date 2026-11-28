package compiler.interpreter;

import compiler.lexer.Token;
import compiler.semantic.DataType;
import java.util.*;

/** Runtime values in lexical scopes. A new instance is used for each run. */
final class Environment {
    static final class Slot {
        final DataType type;
        final boolean constant;
        Object value;
        Slot(DataType type, boolean constant, Object value) {
            this.type = type; this.constant = constant; this.value = value;
        }
        void set(Token name, Object value) {
            if (constant) throw new InterpreterException(name, "Cannot modify constant");
            this.value = value;
        }
    }
    private final Deque<Map<String, Slot>> scopes = new ArrayDeque<>();
    Environment() { enter(); }
    void enter() { scopes.push(new HashMap<>()); }
    void leave() { scopes.pop(); }
    void declare(Token name, DataType type, boolean constant, Object value) {
        scopes.peek().put(name.lexeme(), new Slot(type, constant, value));
    }
    Slot get(Token name) {
        for (var scope : scopes) {
            Slot slot = scope.get(name.lexeme());
            if (slot != null) return slot;
        }
        throw new InterpreterException(name, "Undefined variable: " + name.lexeme());
    }
}
