package compiler.interpreter;


import compiler.CompilationResult;
import static compiler.CompilationResult.Stage.*;
import java.util.Objects;

/** Interpreter regression suite; no external test libraries required. */
public final class InterpreterTest {
    private static final XecromInterpreter compiler = new XecromInterpreter();
    private static int passed, total;

    private static void test(String name, String body, String input,
                             CompilationResult.Stage stage, String output,
                             String diagnostic, Integer exit) {
        total++;
        try {
            var r = compiler.run("shuru\n" + body + "\nant\n", input);
            boolean ok = r.stage() == stage && r.output().equals(output)
                    && r.diagnostic().contains(diagnostic)
                    && (exit == null || Objects.equals(exit, r.exitCode()));
            if (ok) { passed++; System.out.println("PASS: " + name); }
            else System.out.println("FAIL: " + name + "\n  Expected: " + stage
                    + " output=[" + output + "] diagnostic contains [" + diagnostic + "]"
                    + "\n  Actual: " + r.consoleText() + " (" + r.stage() + ")");
        } catch (RuntimeException e) { System.out.println("FAIL: " + name + ": " + e); }
    }
    private static void ok(String name, String body, String input, String output) {
        test(name, body, input, SUCCESS, output, "", 0);
    }
    private static void bad(String name, String body, String diagnostic) {
        test(name, body, "", ANALYSIS, "", diagnostic, null);
    }
    public static void main(String[] args) {
        ok("Hello", "chap_de @ \"Namaste\"", "", "Namaste");
        ok("Precedence", "chap_de @ 10 + 20 * 3 @ \" \" @ (10 + 20) * 3", "", "70 90");
        ok("Integer arithmetic", "chap_de @ 17 / 5 @ \" \" @ 17 % 5 @ \" \" @ -5", "", "3 2 -5");
        ok("Numeric types", "ank a = 7\npoint_me f = 1.5\nbda_ank d = 2.5\nlamba_ank big = 9876543210\nchap_de @ a @ \" \" @ f + d @ \" \" @ big", "", "7 4 9876543210");
        ok("String and char", "sabdh s = \"Hello\" + \" World\"\nakshar c = 'A'\nchap_de @ s @ \" \" @ c", "", "Hello World A");
        ok("Boolean keywords", "bool a = sahi\nbool b = galat\nchap_de @ a @ \" \" @ b @ \" \" @ (a && !b)", "", "1 0 1");
        ok("Constant and inference", "ek_saman ank MAX = 10\nmaan_le n = MAX + 5\nchap_de @ n", "", "15");
        ok("Two inputs", "ank a\nank b\nvalue_le $ a $ b\nchap_de @ \"Jod: \" @ a + b", "10 20\n", "Jod: 30");
        ok("Multiline input", "ank a\nank b\nvalue_le $ a $ b\nchap_de @ a - b", "10\n20\n", "-10");
        ok("Else branch", "agar (galat) ->\nchap_de @ \"yes\"\n<-\nnahi_to ->\nchap_de @ \"no\"\n<-", "", "no");
        ok("While loop", "ank i = 1\njab_tak (i <= 3) ->\nchap_de @ i\ni = i + 1\n<-", "", "123");
        ok("Factorial", "ank result = 1\niske_liye (ank i = 1, i <= 5, i = i + 1) ->\nresult = result * i\n<-\nchap_de @ result", "", "120");
        ok("Continue and break", "iske_liye (ank i = 1, i <= 6, i = i + 1) ->\nagar (i == 3) ->\njari_rakh\n<-\nagar (i == 5) ->\nrukja\n<-\nchap_de @ i @ \"\\n\"\n<-", "", "1\n2\n4\n");
        ok("Nested loops", "iske_liye (ank i = 1, i <= 2, i = i + 1) ->\niske_liye (ank j = 1, j <= 2, j = j + 1) ->\nchap_de @ i @ j @ \" \"\n<-\n<-", "", "11 12 21 22 ");
        ok("Default values", "ank a\nbool b\nsabdh s\nchap_de @ a @ b @ s", "", "00");
        ok("Comments and Unicode", "// comment\nchap_de @ \"नमस्ते\\n\"", "", "नमस्ते\n");
        ok("Early return", "chap_de @ \"before\"\nbapas_kar 0\nchap_de @ \"after\"", "", "before");
        bad("Undefined variable", "chap_de @ missing", "Undefined variable");
        bad("Duplicate variable", "ank a = 1\nank a = 2", "Duplicate declaration");
        bad("Type mismatch", "ank a = \"hello\"", "Type mismatch");
        bad("Constant assignment", "ek_saman ank MAX = 10\nMAX = 20", "Cannot modify constant");
        bad("Constant input", "ek_saman ank MAX = 10\nvalue_le $ MAX", "Cannot modify constant");
        bad("Non-boolean condition", "agar (1) ->\n<-", "Condition must be BOOL");
        bad("Scope", "agar (sahi) ->\nank local = 2\n<-\nchap_de @ local", "Undefined variable");
        bad("Break outside loop", "rukja", "only allowed inside a loop");
        bad("Continue outside loop", "jari_rakh", "only allowed inside a loop");
        bad("Invalid inference", "maan_le x = khali", "non-null initializer");
        bad("Semicolon", "ank a = 1;", "newline");
        bad("Missing block end", "agar (sahi) ->\nchap_de @ 1", "Expected '<-'");
        bad("Old true keyword", "bool x = true", "Undefined variable");
        bad("Old false keyword", "bool x = false", "Undefined variable");
        bad("Old continue keyword", "iske_liye (ank i = 0, i < 1, i = i + 1) ->\njar_rakh\n<-", "");
        test("Nonzero exit", "chap_de @ \"before\"\nbapas_kar 7", "", EXECUTION, "before", "code 7", 7);
        test("Loop guard", "jab_tak (sahi) ->\n<-", "", EXECUTION, "", "", null);
        test("Missing input", "ank a\nvalue_le $ a", "", EXECUTION, "", "Missing input", null);
        test("Invalid input", "ank a\nvalue_le $ a", "abc", EXECUTION, "", "Invalid input", null);
        test("Zero division", "chap_de @ 5 / 0", "", EXECUTION, "", "Division by zero", null);
        test("Overflow", "ank a = 2147483647\nchap_de @ a + 1", "", EXECUTION, "", "Integer overflow", null);
        ok("Short circuit", "chap_de @ (galat && (1 / 0 == 0)) @ (sahi || (1 / 0 == 0))", "", "01");
        ok("Long precision", "chap_de @ (9223372036854775807 > 9223372036854775806)", "", "1");
        ok("Float formatting", "point_me x = 1.25\nchap_de @ x @ \" \" @ 0.000001", "", "1.25 1e-06");
        ok("Boolean input", "bool x\nvalue_le $ x\nchap_de @ x", "sahi", "1");
        test("String growth limit", "sabdh s = \"a\"\njab_tak (sahi) ->\ns = s + s\n<-", "", EXECUTION, "", "String size limit", null);
        String chunk = "x".repeat(1024);
        test("Output cap", "jab_tak (sahi) ->\nchap_de @ \"" + chunk + "\"\n<-", "", EXECUTION, chunk.repeat(1024), "Output limit", null);
        var timed = new XecromInterpreter(1).run("shuru\njab_tak (sahi) ->\n<-\nant", "");
        total++;
        if (timed.stage() == EXECUTION && timed.diagnostic().contains("timed out")) {
            passed++; System.out.println("PASS: Time limit");
        } else System.out.println("FAIL: Time limit: " + timed);
        System.out.printf("%n%d/%d regression tests passed.%n", passed, total);
        if (passed != total) throw new AssertionError("Regression failures: " + (total - passed));
    }
}
