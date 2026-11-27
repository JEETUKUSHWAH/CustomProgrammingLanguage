package ide;

import compiler.CompilerService;
import javax.swing.*;
import java.awt.*;

public class XekromeIDE extends JFrame {
    private final JTextArea editor = new JTextArea("print(\"Hello World!\");\n");
    private final JTextArea console = new JTextArea();
    private final JButton run = new JButton("Run");

    public XekromeIDE(CompilerService compiler) {
        super("Xekrom IDE");
        setSize(900, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        Font font = new Font(Font.MONOSPACED, Font.PLAIN, 16);
        editor.setFont(font);
        console.setFont(font);
        console.setEditable(false);

        JSplitPane split = new JSplitPane(
            JSplitPane.VERTICAL_SPLIT,
            new JScrollPane(editor),
            new JScrollPane(console)
        );
        split.setResizeWeight(0.7);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbar.add(run);

        add(toolbar, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);

        run.addActionListener(e -> {
            String source = editor.getText();
            run.setEnabled(false);
            console.setText("Running...\n");

            new SwingWorker<String, Void>() {
                @Override
                protected String doInBackground() {
                    return compiler.compileAndRun(source);
                }

                @Override
                protected void done() {
                    try {
                        console.setText(get());
                    } catch (Exception ex) {
                        console.setText(ex.toString());
                    } finally {
                        run.setEnabled(true);
                    }
                }
            }.execute();
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() ->
            new XekromeIDE(source -> "Mock compiler output").setVisible(true)
        );
    }
}