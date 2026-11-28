package compiler.runtime;

import java.nio.file.*;

/** Requires host G++; builds but never launches generated executables. */
public final class NativeBuildTest {
    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        System.out.println("PASS: " + description);
    }
    public static void main(String[] args) throws Exception {
        var service = new NativeBuildService();
        Path dir = Files.createTempDirectory("xecrom-build-test-");
        Path target = dir.resolve("hello.exe");
        try {
            String valid = "shuru\nchap_de @ \"Namaste\"\nant\n";
            String result = service.build(valid, target, false);
            check(result.startsWith("Build successful:") && Files.size(target) > 0, "Build creates executable: " + result);
            byte[] previous = Files.readAllBytes(target);
            check(service.build(valid, target, false).contains("already exists"), "Unapproved overwrite rejected");
            check(service.build("shuru\nchap_de @ missing\nant\n", target, true).startsWith("Error [ANALYSIS]"), "Invalid source rejected");
            check(java.util.Arrays.equals(previous, Files.readAllBytes(target)), "Failed build preserves existing executable");
            check(service.build(valid, target, true).startsWith("Build successful:"), "Approved overwrite succeeds");
        } finally { Files.deleteIfExists(target); Files.deleteIfExists(dir); }
    }
}
