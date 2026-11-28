package compiler.runtime;

import compiler.XecromCompiler;
import java.nio.file.Files;
import java.nio.file.Path;

public final class RuntimeDemo {
    public static void main(String[] args) throws Exception {
        String source = args.length > 0 ? Files.readString(Path.of(args[0])) : """
                shuru
                    ank a
                    ank b
                    value_le $ a $ b
                    chap_de @ "Result: " @ a + b @ "\\n"
                ant
                """;
        String input = args.length > 1 ? Files.readString(Path.of(args[1])) : "10 20\n";
        var result = new XecromCompiler().run(source, input);
        System.out.print(result.consoleText());
        if (!result.success()) System.exit(1);
    }
}
