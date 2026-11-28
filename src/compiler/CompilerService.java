package compiler;

@FunctionalInterface
public interface CompilerService {
    String compileAndRun(String sourceCode);

    /** Existing frontend mocks can continue to implement only the one-argument method. */
    default String compileAndRun(String sourceCode, String input) {
        if (input != null && !input.isEmpty())
            throw new UnsupportedOperationException("This compiler service does not support input");
        return compileAndRun(sourceCode);
    }
}
