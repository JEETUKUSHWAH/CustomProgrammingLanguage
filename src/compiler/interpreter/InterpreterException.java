package compiler.interpreter;

import compiler.lexer.Token;

/** An error in execution of a Xecrom program. */
public final class InterpreterException extends RuntimeException {
    public InterpreterException(String message) { super(message); }
    public InterpreterException(Token token, String message) {
        super("Runtime error at " + token.line() + ":" + token.column() + ": " + message);
    }
}
