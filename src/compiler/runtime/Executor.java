package compiler.runtime;

import java.io.IOException;
import java.nio.file.Path;

public final class Executor {
    private final long timeoutMillis;
    public Executor(long timeoutMillis) { this.timeoutMillis = timeoutMillis; }

    public record Result(boolean success, Integer exitCode, String output, String diagnostic) {}

    public Result execute(Path executable, Path input) throws IOException, InterruptedException {
        executable = executable.toAbsolutePath();
        var result = ProcessRunner.run(new ProcessBuilder(executable.toString()),
                executable.getParent(), input.toAbsolutePath(), timeoutMillis);
        return new Result(result.success(), result.exitCode(), result.output(), result.problem());
    }
}
