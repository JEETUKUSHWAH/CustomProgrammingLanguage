package compiler;

/** A result suitable for a desktop IDE console. */
public record CompilationResult(Stage stage, String output, String diagnostic,
                                Integer exitCode, String generatedCpp) {
    public enum Stage { SUCCESS, ANALYSIS, NATIVE_COMPILATION, EXECUTION, SYSTEM }
    public boolean success() { return stage == Stage.SUCCESS; }
    public String consoleText() {
        if (success()) return output;
        return (output.isEmpty() ? "" : output + (output.endsWith("\n") ? "" : "\n"))
                + "Error [" + stage + "]: " + diagnostic;
    }
}
