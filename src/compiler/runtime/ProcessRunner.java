package compiler.runtime;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.*;

/** Bounded merged stdout/stderr capture. No shell is involved. */
final class ProcessRunner {
    private static final int MAX_OUTPUT = 1024 * 1024;
    record Result(Integer exitCode, String output, String problem) {
        boolean success() { return problem == null && exitCode != null && exitCode == 0; }
    }

    static Result run(ProcessBuilder builder, Path directory, Path input, long timeoutMillis)
            throws IOException, InterruptedException {
        builder.directory(directory.toFile()).redirectErrorStream(true);
        if (input != null) builder.redirectInput(input.toFile());
        Process p = builder.start();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        FutureTask<Boolean> reader = new FutureTask<>(() -> {
            try (var stream = p.getInputStream()) {
                byte[] chunk = new byte[8192];
                int n;
                while ((n = stream.read(chunk)) != -1) {
                    int remaining = MAX_OUTPUT - buffer.size();
                    buffer.write(chunk, 0, Math.min(n, remaining));
                    if (n > remaining) {
                        p.destroyForcibly();
                        return true;
                    }
                }
                return false;
            }
        });
        Thread.ofVirtual().start(reader);
        try {
            if (input == null) p.getOutputStream().close();
            boolean timedOut = !p.waitFor(timeoutMillis, TimeUnit.MILLISECONDS);
            if (timedOut) {
                p.destroyForcibly();
                p.waitFor(2, TimeUnit.SECONDS);
            }
            boolean limited;
            try {
                limited = reader.get(2, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                throw new IOException("Could not capture process output", e.getCause());
            } catch (TimeoutException e) {
                throw new IOException("Process output did not close", e);
            }
            Integer exit = p.isAlive() ? null : p.exitValue();
            String problem = timedOut ? "Process timed out after " + timeoutMillis + " ms"
                    : limited ? "Output exceeded 1 MiB limit"
                    : exit == null ? "Process did not exit"
                    : exit != 0 ? "Process exited with code " + exit : null;
            return new Result(exit, buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"), problem);
        } finally {
            if (p.isAlive()) p.destroyForcibly();
            if (!reader.isDone()) reader.cancel(true);
        }
    }
}
