package compiler.semantic;

import compiler.parsetree.Program;
import compiler.parsetree.Statement;
import compiler.lexer.Lexer;
import compiler.parser.Parser;

public final class SemanticTest {
    private static int passed;
    private static Program parse(String body) {
        return new Parser(new Lexer("shuru\n" + body + "\nant\n").tokenize()).parse();
    }
    private static void valid(String body) {
        new SemanticAnalyzer().analyze(parse(body));
        passed++;
    }
    private static void invalid(String body, String expected) {
        Program p = parse(body);
        try {
            new SemanticAnalyzer().analyze(p);
        } catch (IllegalArgumentException ex) {
            if (!ex.getMessage().startsWith("Semantic error at ") || !ex.getMessage().contains(expected))
                throw new AssertionError("Unexpected error: " + ex.getMessage(), ex);
            passed++;
            return;
        }
        throw new AssertionError("Expected error: " + expected);
    }
    public static void main(String[] args) {
        valid("ank x = 10\nchap_de @ x + 2");
        valid("point_me x = 3.14\nbda_ank y = x + 2");
        valid("lamba_ank x = 9876543210");
        valid("sabdh x = \"Namaste\" + \" Duniya\"\nakshar c = 'A'\nchap_de @ x @ c");
        valid("bool x = sahi\nagar (x && !galat) ->\nchap_de @ x\n<-");
        valid("ank n\nvalue_le $ n\nchap_de @ n");
        valid("ek_saman ank MAX = 10\nchap_de @ MAX");
        valid("iske_liye (ank i = 0, i < 5, i = i + 1) ->\nagar (i == 2) ->\njari_rakh\n<-\nrukja\n<-");
        valid("ank i = 0\njab_tak (i < 5) ->\ni = i + 1\n<-\nbapas_kar 0");
        valid("agar (sahi) ->\nank x = 1\n<-\nnahi_to ->\nank x = 2\n<-");
        valid("bapas_kar");
        invalid("chap_de @ y", "Undefined variable: y");
        invalid("ank x = \"Namaste\"", "Type mismatch");
        invalid("ank x = 1\nank x = 2", "Duplicate declaration");
        invalid("ank x = 1\nagar (sahi) ->\nank x = 2\n<-", "Duplicate declaration");
        invalid("ek_saman ank MAX = 100\nMAX = 200", "Cannot modify constant");
        invalid("ek_saman ank MAX = 100\nvalue_le $ MAX", "Cannot modify constant");
        invalid("rukja", "only allowed inside a loop");
        invalid("jari_rakh", "only allowed inside a loop");
        invalid("agar (10) ->\n<-", "Condition must be BOOL");
        invalid("jab_tak (1) ->\n<-", "Condition must be BOOL");
        invalid("agar (sahi) ->\nank x = 1\n<-\nchap_de @ x", "Undefined variable: x");
        invalid("iske_liye (ank i = 0, i < 5, i = i + 1) ->\n<-\nchap_de @ i", "Undefined variable: i");
        invalid("ank x = 3.14", "Type mismatch");
        invalid("chap_de @ 3.14 % 2", "requires integers");
        invalid("chap_de @ \"a\" - \"b\"", "requires numeric operands");
        invalid("chap_de @ 1 && sahi", "require BOOL operands");
        invalid("maan_le x = khali", "non-null initializer");
        invalid("bapas_kar \"hi\"", "requires an ank exit code");
        invalid("lamba_ank x = 9223372036854775808", "exceeds signed 64-bit range");
        Program p = parse("maan_le x = 10 + 20 * 3\nmaan_le s = \"Xecrom\"\nmaan_le d = 2.5");
        SemanticAnalyzer a = new SemanticAnalyzer();
        a.analyze(p);
        DataType[] expected = {DataType.INT, DataType.STRING, DataType.DOUBLE};
        for (int i = 0; i < expected.length; i++) {
            if (a.declarationTypes().get((Statement.Declaration)p.statements().get(i)) != expected[i])
                throw new AssertionError("Incorrect inferred type");
            passed++;
        }
        a.analyze(parse("ank x = 1"));
        if (a.declarationTypes().size() != 1) throw new AssertionError("Analyzer not reset");
        passed++;
        System.out.println("All " + passed + " semantic checks passed.");
    }
}
