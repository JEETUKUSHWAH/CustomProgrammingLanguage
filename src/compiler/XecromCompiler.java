package compiler;

import compiler.codegen.CppGenerator;
import compiler.lexer.Lexer;
import compiler.parser.Parser;
import compiler.runtime.NativeCompiler;
import compiler.runtime.Executor;
import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;
import static compiler.CompilationResult.Stage;

/** Stateless facade: one invocation = one isolated temporary workspace. Not a security sandbox. */
public final class XecromCompiler implements CompilerService {
    private final String gpp;
    private final long compileTimeoutMillis, runTimeoutMillis;

    public XecromCompiler() { this("g++", 30_000, 5_000); }

    public XecromCompiler(String gpp, long compileTimeoutMillis, long runTimeoutMillis) {
        if (compileTimeoutMillis <= 0 || runTimeoutMillis <= 0)
            throw new IllegalArgumentException("Timeouts must be positive");
        this.gpp = java.util.Objects.requireNonNull(gpp);
        this.compileTimeoutMillis = compileTimeoutMillis;
        this.runTimeoutMillis = runTimeoutMillis;
    }

    @Override public String compileAndRun(String sourceCode) { return compileAndRun(sourceCode, ""); }
    @Override public String compileAndRun(String sourceCode, String input) {
        return run(sourceCode, input).consoleText();
    }

    public CompilationResult run(String sourceCode, String input) {
        String cpp;
        try {
            var tokens = new Lexer(sourceCode).tokenize();
            var program = new Parser(tokens).parse();
            // Generator also runs semantic analysis internally.
            cpp = new CppGenerator().generate(program);
        } catch (IllegalArgumentException e) {
            return new CompilationResult(Stage.ANALYSIS, "", e.getMessage(), null, "");
        }

        Path dir = null;
        Stage stage = Stage.SYSTEM;
        try {
            dir = Files.createTempDirectory("xecrom-run-");
            Path source = dir.resolve("main.cpp");
            Path executable = dir.resolve("main.exe");
            Path stdin = dir.resolve("input.txt");
            Files.writeString(source, cpp);
            Files.writeString(stdin, input == null ? "" : input);

            stage = Stage.NATIVE_COMPILATION;
            var compiled = new NativeCompiler(gpp, compileTimeoutMillis).compile(source, executable);
            if (!compiled.success())
                return new CompilationResult(stage, "", compiled.diagnostic() + "\n" + compiled.output(), compiled.exitCode(), cpp);

            stage = Stage.EXECUTION;
            var executed = new Executor(runTimeoutMillis).execute(executable, stdin);
            return new CompilationResult(executed.success() ? Stage.SUCCESS : stage,
                    executed.output(), executed.success() ? "" : executed.diagnostic(), executed.exitCode(), cpp);
        } catch (IOException e) {
            String hint = stage == Stage.NATIVE_COMPILATION ? "Check G++ installation and PATH. " : "";
            return new CompilationResult(stage, "", hint + e.getMessage(), null, cpp);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new CompilationResult(stage, "", "Compilation or execution interrupted", null, cpp);
        } finally {
            if (dir != null) cleanup(dir);
        }
    }

    private static void cleanup(Path dir) {
        try (var files = Files.walk(dir)) {
            for (Path path : files.sorted(Comparator.reverseOrder()).toList()) {
                try { Files.deleteIfExists(path); }
                catch (IOException e) { path.toFile().deleteOnExit(); }
            }
        } catch (IOException e) { dir.toFile().deleteOnExit(); }
    }
}