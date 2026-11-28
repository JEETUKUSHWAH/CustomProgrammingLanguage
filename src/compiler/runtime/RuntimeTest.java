package compiler.runtime;

import compiler.XecromCompiler;
import compiler.CompilerService;
import compiler.CompilationResult.Stage;
import java.nio.file.*;
import java.util.Comparator;

public final class RuntimeTest {
    private static int passed;
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        passed++;
    }
    private static String program(String body) { return "shuru\n" + body + "\nant\n"; }
    public static void main(String[] args) throws Exception {
        XecromCompiler c = new XecromCompiler("g++", 30_000, 800);
        var hello = c.run(program("chap_de @ \"Namaste\""), "");
        check(hello.success() && hello.output().equals("Namaste"), hello.toString());
        check(hello.generatedCpp().contains("std::cout"), "Missing generated C++");
        var math = c.run(program("ank a = 10\nchap_de @ a + 20 * 3"), "");
        check(math.success() && math.output().equals("70"), math.toString());
        var input = c.run(program("ank a\nank b\nvalue_le $ a $ b\nchap_de @ a + b"), "10 20\n");
        check(input.success() && input.output().equals("30"), input.toString());
        var utf = c.run(program("chap_de @ \"नमस्ते\\n\""), "");
        check(utf.success() && utf.output().equals("नमस्ते\n"), utf.toString());
        var loop = c.run(program("iske_liye (ank i = 1, i <= 3, i = i + 1) ->\nchap_de @ i @ \"\\n\"\n<-"), "");
        check(loop.success() && loop.output().equals("1\n2\n3\n"), loop.toString());
        var semantic = c.run(program("chap_de @ missing"), "");
        check(semantic.stage() == Stage.ANALYSIS && semantic.diagnostic().contains("Undefined variable"), semantic.toString());
        var lexical = c.run(program("ank a = 2;"), "");
        check(lexical.stage() == Stage.ANALYSIS, lexical.toString());
        var syntax = c.run(program("ank a ="), "");
        check(syntax.stage() == Stage.ANALYSIS, syntax.toString());
        var nonzero = c.run(program("chap_de @ \"before\"\nbapas_kar 7"), "");
        check(nonzero.stage() == Stage.EXECUTION && nonzero.exitCode() == 7 && nonzero.output().equals("before"), nonzero.toString());
        var timeout = c.run(program("jab_tak (sahi) ->\n<-"), "");
        check(timeout.stage() == Stage.EXECUTION && timeout.diagnostic().contains("timed out"), timeout.toString());
        var flood = c.run(program("jab_tak (sahi) ->\nchap_de @ \"0123456789012345678901234567890123456789\"\n<-"), "");
        check(flood.stage() == Stage.EXECUTION && flood.diagnostic().contains("Output exceeded"), flood.diagnostic());
        var missingGpp = new XecromCompiler("xecrom-nonexistent-gpp-xyz", 1000, 1000).run(program("chap_de @ 1"), "");
        check(missingGpp.stage() == Stage.NATIVE_COMPILATION && missingGpp.diagnostic().contains("PATH"), missingGpp.toString());
        CompilerService service = c;
        check(service.compileAndRun(program("chap_de @ 42")).equals("42"), "Legacy interface failed");
        check(service.compileAndRun(program("ank x\nvalue_le $ x\nchap_de @ x"), "9\n").equals("9"), "Input overload failed");
        Path dir = Files.createTempDirectory("xecrom-bad-cpp-");
        try {
            Path cpp = dir.resolve("bad.cpp");
            Files.writeString(cpp, "not valid cpp!");
            var bad = new NativeCompiler("g++", 30000).compile(cpp, dir.resolve("bad.exe"));
            check(!bad.success() && bad.exitCode() != 0 && !bad.output().isBlank(), "Expected native compiler diagnostics");
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
            }
        }
        System.out.println("All " + passed + " runtime checks passed.");
    }
}
