package compiler.semantic;

import compiler.lexer.Token;

public record Symbol(Token name, DataType type, boolean constant) {}
