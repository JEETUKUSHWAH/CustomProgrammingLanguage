package compiler.semantic;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

public final class SymbolTable {
    private final Deque<Map<String, Symbol>> scopes = new ArrayDeque<>();

    public SymbolTable() { enterScope(); }
    public void enterScope() { scopes.push(new HashMap<>()); }
    public void exitScope() {
        if (scopes.size() == 1) throw new IllegalStateException("Cannot exit global scope");
        scopes.pop();
    }
    public Symbol lookup(String name) {
        for (Map<String, Symbol> scope : scopes) {
            Symbol symbol = scope.get(name);
            if (symbol != null) return symbol;
        }
        return null;
    }
    public void declare(Symbol symbol) {
        String name = symbol.name().lexeme();
        if (lookup(name) != null) throw new IllegalArgumentException("Duplicate declaration: " + name);
        scopes.peek().put(name, symbol);
    }
}
