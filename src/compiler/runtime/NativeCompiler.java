package compiler.runtime;

import java.io.IOException;
import java.nio.file.Path;

public final class NativeCompiler {
    private final String gpp;
    private final long timeoutMillis;

    public NativeCompiler(String gpp, long timeoutMillis) {
        this.gpp = gpp;
        this.timeoutMillis = timeoutMillis;
    }

    public record Result(boolean success, Integer exitCode, String output, String diagnostic) {}

    public Result compile(Path source, Path executable) throws IOException, InterruptedException {
        source = source.toAbsolutePath();
        executable = executable.toAbsolutePath();
        var result = ProcessRunner.run(new ProcessBuilder(gpp, "-std=c++17",
                source.toString(), "-o", executable.toString()), source.getParent(), null, timeoutMillis);
        return new Result(result.success(), result.exitCode(), result.output(), result.problem());
    }
}
