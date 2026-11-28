package compiler.runtime;

import compiler.codegen.CppGenerator;
import compiler.lexer.Lexer;
import compiler.parser.Parser;
import java.nio.file.*;
import java.io.IOException;
import java.util.Comparator;

/** Builds an executable at an explicit destination; never runs it. */
public final class NativeBuildService {
    public String build(String source, Path destination, boolean replace) {
        final String cpp;
        try { cpp = new CppGenerator().generate(new Parser(new Lexer(source).tokenize()).parse()); }
        catch (IllegalArgumentException e) { return "Error [ANALYSIS]: " + e.getMessage(); }
        catch (StackOverflowError e) { return "Error [ANALYSIS]: Program nesting exceeds supported limit"; }
        Path dir = null;
        try {
            destination = destination.toAbsolutePath().normalize();
            if (Files.exists(destination) && !replace) return "Error [BUILD]: Destination already exists";
            dir = Files.createTempDirectory(destination.getParent(), ".xecrom-build-");
            Path cppFile = dir.resolve("main.cpp"), exe = dir.resolve("main.exe");
            Files.writeString(cppFile, cpp);
            var result = new NativeCompiler("g++", 30_000).compile(cppFile, exe);
            if (!result.success()) return "Error [NATIVE_COMPILATION]: " + result.diagnostic() + "\n" + result.output();
            if (replace) Files.move(exe, destination, StandardCopyOption.REPLACE_EXISTING);
            else Files.move(exe, destination);
            return "Build successful: " + destination + "\nThe executable was not launched. Windows security policies still apply.";
        } catch (IOException e) { return "Error [BUILD]: " + e.getMessage() + "\nCheck G++ installation, PATH and output folder."; }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return "Error [BUILD]: Interrupted"; }
        finally {
            if (dir != null) {
                try (var paths = Files.walk(dir)) {
                    for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) {
                        try { Files.deleteIfExists(p); } catch(IOException ignored) { p.toFile().deleteOnExit(); }
                    }
                } catch (IOException ignored) { dir.toFile().deleteOnExit(); }
            }
        }
    }
}
