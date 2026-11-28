package compiler.semantic;

public enum DataType {
    INT, LONG, FLOAT, DOUBLE, CHAR, STRING, BOOL, NULL;

    public boolean isNumeric() {
        return this == INT || this == LONG || this == FLOAT || this == DOUBLE;
    }
    public boolean isIntegral() { return this == INT || this == LONG; }
    public static DataType promote(DataType a, DataType b) {
        if (!a.isNumeric() || !b.isNumeric()) throw new IllegalArgumentException("Expected numeric types");
        if (a == DOUBLE || b == DOUBLE) return DOUBLE;
        if (a == FLOAT || b == FLOAT) return FLOAT;
        if (a == LONG || b == LONG) return LONG;
        return INT;
    }
    public boolean accepts(DataType source) {
        if (this == source && this != NULL) return true;
        return switch (this) {
            case LONG -> source == INT;
            case FLOAT, DOUBLE -> source.isNumeric();
            default -> false;
        };
    }
}
