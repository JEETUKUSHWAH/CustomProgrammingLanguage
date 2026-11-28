package compiler.codegen;

import compiler.lexer.Lexer;
import compiler.parser.Parser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;

public final class CppGeneratorTest {
    private static int passed, nativePassed;
    private static boolean nativeTests;

    private static String generate(String body) {
        var program = new Parser(new Lexer("shuru\n" + body + "\nant\n").tokenize()).parse();
        return new CppGenerator().generate(program);
    }

    private static void check(String body, String input, String expected, String... fragments) throws Exception {
        String cpp = generate(body);
        for (String fragment : fragments) {
            if (!cpp.contains(fragment)) throw new AssertionError("Missing " + fragment + " in:\n" + cpp);
        }
        passed++;
        if (nativeTests) {
            Path dir = Files.createTempDirectory("xecrom-test-");
            try {
                Path source = dir.resolve("main.cpp");
                Path exe = dir.resolve("main.exe");
                Path stdin = dir.resolve("input.txt");
                Path stdout = dir.resolve("output.txt");
                Files.writeString(source, cpp);
                Files.writeString(stdin, input);
                run(new ProcessBuilder("g++", "-std=c++17", source.toString(), "-o", exe.toString())
                        .redirectErrorStream(true).redirectOutput(stdout.toFile()), stdout, 0);
                run(new ProcessBuilder(exe.toString()).redirectInput(stdin.toFile())
                        .redirectErrorStream(true).redirectOutput(stdout.toFile()), stdout, 0);
                String actual = Files.readString(stdout).replace("\r\n", "\n");
                if (!expected.equals(actual)) throw new AssertionError("Expected [" + expected + "] got [" + actual + "]\n" + cpp);
                nativePassed++;
            } finally {
                try (var paths = Files.walk(dir)) {
                    for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
                }
            }
        }
    }

    private static void run(ProcessBuilder builder, Path log, int expectedExit) throws Exception {
        Process p = builder.start();
        if (!p.waitFor(20, TimeUnit.SECONDS)) {
            p.destroyForcibly().waitFor();
            throw new AssertionError("Process timed out: " + builder.command());
        }
        if (p.exitValue() != expectedExit) throw new AssertionError("Process failed: " + Files.readString(log));
    }

    public static void main(String[] args) throws Exception {
        nativeTests = args.length > 0 && args[0].equals("--native");
        check("chap_de @ \"Namaste\"", "", "Namaste", "std::cout << std::string(\"Namaste\", 7);");
        check("ank x = 10 + 20 * 3\nchap_de @ x", "", "70", "(10 + (20 * 3))");
        check("maan_le x = 0009\nek_saman lamba_ank big = 9876543210\nchap_de @ x @ big", "", "99876543210", "int xecrom_v_x = 9;", "const long long xecrom_v_big = 9876543210LL;");
        check("maan_le s = \"a\" + \"b\"\nchap_de @ s @ (\"a\" == \"a\")", "", "ab1", "std::string xecrom_v_s");
        check("ank n\nvalue_le $ n\nchap_de @ n + 1", "41\n", "42", "int xecrom_v_n{};", "std::cin >> xecrom_v_n;");
        check("agar (galat) ->\nchap_de @ \"wrong\"\n<-\nnahi_to ->\nchap_de @ \"right\"\n<-", "", "right", "if (galat) {", "else {");
        check("ank i = 0\njab_tak (i < 3) ->\nchap_de @ i\ni = i + 1\n<-", "", "012", "while ((xecrom_v_i < 3)) {");
        check("iske_liye (ank i = 0, i < 6, i = i + 1) ->\nagar (i == 2) ->\njar_rakh\n<-\nagar (i == 4) ->\nrukja\n<-\nchap_de @ i\n<-", "", "013", "for (int xecrom_v_i = 0;", "continue;", "break;");
        check("point_me f = 1.5\nbda_ank d = 2.5\nakshar c = 'A'\nbool ok = sahi\nchap_de @ f + d @ c @ ok", "", "4A1", "float xecrom_v_f", "double xecrom_v_d", "char xecrom_v_c", "bool xecrom_v_ok");
        check("ank class = 1\nank _x = 2\nank x__y = 3\nank x_uy = 4\nchap_de @ class @ _x @ x__y @ x_uy", "", "1234", "xecrom_v_class", "xecrom_hidden_ux", "xecrom_v_x_u_uy");
        check("chap_de @ \"नमस्ते\\n\" @ '\\'' @ \"\\\"\\\\\"", "", "नमस्ते\n'\"\\", "std::string(");
        check("chap_de @ - -5\nbapas_kar\nchap_de @ 10", "", "5", "(- (- 5))", "return 0;");
        try {
            generate("chap_de @ missing");
            throw new AssertionError("Invalid code was accepted");
        } catch (IllegalArgumentException e) {
            if (!e.getMessage().contains("Undefined variable")) throw e;
            passed++;
        }
        var generator = new CppGenerator();
        var p = new Parser(new Lexer("shuru\nchap_de @ 1\nant").tokenize()).parse();
        if (!generator.generate(p).equals(generator.generate(p))) throw new AssertionError("Generator did not reset");
        passed++;
        System.out.println("All " + passed + " code generation checks passed.");
        if (nativeTests) System.out.println("All " + nativePassed + " native execution checks passed.");
    }
}
