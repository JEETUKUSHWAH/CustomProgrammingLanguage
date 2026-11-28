package compiler.parser;

import compiler.parsetree.*;
import compiler.lexer.Lexer;

public class ControlFlowTest {
    private static int checks;
    public static void main(String[] args) {
        var program = parse("""
                shuru
                
                    ank number = 10
                
                    agar (number > 0) ->
                        chap_de @ "Positive number"
                    <-
                    nahi_to ->
                        chap_de @ "Negative or zero"
                    <-
                
                    iske_liye (ank i = 1, i <= 10, i = i + 1) ->
                
                        agar (i == 5) ->
                            jari_rakh
                        <-
                
                        agar (i == 8) ->
                            rukja
                        <-
                
                        chap_de @ i
                
                    <-
                
                    bapas_kar 0
                
                ant
            """);
        program.statements().forEach(System.out::println);
        check(program.statements().size() == 4, "top-level statements");
        var branch = (Statement.If) program.statements().get(1);
        check(branch.thenBranch().statements().getFirst() instanceof Statement.Output, "then output");
        check(branch.elseBranch().statements().getFirst() instanceof Statement.Output, "else output");
        var loop = (Statement.For) program.statements().get(2);
        check(loop.initializer() instanceof Statement.Declaration, "for declaration");
        check(loop.update().name().lexeme().equals("i"), "for update");
        check(program.statements().getLast() instanceof Statement.Return r && r.value() != null, "return value");
        var nested = (Statement.While) parse("""
            shuru
            jab_tak (sahi) ->
                agar (x > 5) ->
                    rukja
                <-
                jari_rakh
            <-
            ant
            """).statements().getFirst();
        var nestedIf = (Statement.If) nested.body().statements().getFirst();
        check(nestedIf.thenBranch().statements().getFirst() instanceof Statement.Break, "nested break");
        check(nestedIf.elseBranch() == null, "optional else");
        check(nested.body().statements().get(1) instanceof Statement.Continue, "continue after if");
        check(parse("shuru\nagar (sahi) ->\n<- nahi_to ->\n<-\nant").statements().getFirst() instanceof Statement.If i && i.elseBranch() != null, "same-line else");
        check(parse("shuru\nagar (sahi) ->\n<-\n\n\nnahi_to ->\n<-\nant").statements().getFirst() instanceof Statement.If i && i.elseBranch() != null, "blank lines before else");
        check(parse("shuru\niske_liye (i = 0, i < 5, i = i + 1) ->\n<-\nant").statements().getFirst() instanceof Statement.For f && f.initializer() instanceof Statement.Assignment, "assignment initializer");
        check(parse("shuru\nbapas_kar\nant").statements().getFirst() instanceof Statement.Return r && r.value() == null, "bare return");
        invalid("shuru\nagar (sahi) ->\nchap_de @ 1\nant", "Expected '<-'");
        invalid("shuru\njab_tak (sahi)\n<-\nant", "Expected '->'");
        invalid("shuru\nagar (sahi ->\n<-\nant", "Expected ')'");
        invalid("shuru\nnahi_to ->\n<-\nant", "Expected a statement");
        invalid("shuru\niske_liye (ank i = 0 i < 5, i = i + 1) ->\n<-\nant", "Expected ','");
        invalid("shuru\nagar (sahi) -> chap_de @ 1\n<-\nant", "Expected newline");
        invalid("shuru\n<-\nant", "Expected a statement");
        System.out.println("All " + checks + " control-flow parser checks passed.");
    }
    private static Program parse(String source) { return new Parser(new Lexer(source).tokenize()).parse(); }
    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        checks++;
    }
    private static void invalid(String source, String expected) {
        try { parse(source); } catch (IllegalArgumentException e) {
            check(e.getMessage().contains(expected), e.getMessage()); return;
        }
        throw new AssertionError("Expected error: " + expected);
    }
}
