package ide;

import compiler.CompilerService;
import compiler.interpreter.XecromInterpreter;
import compiler.runtime.NativeBuildService;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.nio.file.*;
import java.util.regex.*;

public class XekromeIDE extends JFrame {
    private final JTextPane editor = new JTextPane();
    private final JTextArea console = new JTextArea();
    private final JTextArea inputArea = new JTextArea(4, 20);
    private final JTextArea numbers = new JTextArea("1");
    private final JButton run = new JButton("Run");
    private final JButton build = new JButton("Build EXE");
    private Path file;
    private boolean dirty;
    private boolean loading;

    private final Pattern syntax = Pattern.compile(
            "\"(?:[^\"\\\\]|\\\\.)*\"" +
                    "|'(?:[^'\\\\]|\\\\.)*'" +
                    "|//[^\\r\\n]*" +
                    "|->|<-|[@$]" +
                    "|\\b(?:shuru|ant|ank|point_me|akshar|sabdh|bda_ank|lamba_ank|khali|" +
                    "ek_saman|maan_le|agar|nahi_to|jab_tak|iske_liye|rukja|jari_rakh|bapas_kar|" +
                    "sabke_liye|surakshit|gupt|chap_de|value_le|bool|sahi|galat)\\b"
    );

    public XekromeIDE(CompilerService compiler) {
        super("XekromeIDE");
        setSize(900, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        Font font = new Font(Font.MONOSPACED, Font.PLAIN, 16);
        editor.setFont(font);
        console.setFont(font);
        console.setEditable(false);
        inputArea.setFont(font);
        inputArea.setToolTipText("Enter all value_le input before clicking Run");
        numbers.setFont(font);
        numbers.setEditable(false);
        numbers.setFocusable(false);
        numbers.setBackground(new Color(235, 235, 235));

        JScrollPane code = new JScrollPane(editor);
        code.setRowHeaderView(numbers);

        JPanel inputPanel = new JPanel(new BorderLayout(0, 4));
        inputPanel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        inputPanel.add(new JLabel("Program input (before Run)"), BorderLayout.NORTH);
        inputPanel.add(new JScrollPane(inputArea), BorderLayout.CENTER);

        JPanel outputPanel = new JPanel(new BorderLayout(0, 4));
        outputPanel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        outputPanel.add(new JLabel("Output / Errors"), BorderLayout.NORTH);
        outputPanel.add(new JScrollPane(console), BorderLayout.CENTER);

        JSplitPane io = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                inputPanel, outputPanel);
        io.setResizeWeight(0.3);

        JSplitPane split = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                code,
                io
        );
        split.setResizeWeight(0.7);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbar.add(run);
        toolbar.add(build);
        run.setToolTipText("Run using the Java interpreter (no G++ or EXE)");
        build.setToolTipText("Compile with Windows G++ without running the executable");
        add(toolbar, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        setJMenuBar(createMenu());

        editor.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { }
        });

        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (canDiscard()) dispose();
            }
        });

        load("shuru\n    ank x = 10 + 20 * 3\n    chap_de @ \"Result: \" @ x\nant\n", null);

        run.addActionListener(e -> {
            String source = editor.getText();
            String input = inputArea.getText();
            run.setEnabled(false);
            build.setEnabled(false);
            console.setText("Running...\n");
            new SwingWorker<String, Void>() {
                @Override
                protected String doInBackground() {
                    return compiler.compileAndRun(source, input);
                }

                @Override
                protected void done() {
                    try {
                        console.setText(get());
                    } catch (Exception ex) {
                        console.setText(ex.toString());
                    } finally {
                        run.setEnabled(true);
                        build.setEnabled(true);
                    }
                }
            }.execute();
        });
        build.addActionListener(e -> buildExecutable());
    }

    private void buildExecutable() {
        JFileChooser picker = new JFileChooser();
        picker.setDialogTitle("Build Windows executable (does not run)");
        picker.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Executable (*.exe)", "exe"));
        if (picker.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path selected = picker.getSelectedFile().toPath();
        if (!selected.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".exe"))
            selected = Path.of(selected + ".exe");
        final Path target = selected;
        boolean replace = Files.exists(target);
        if (replace && JOptionPane.showConfirmDialog(this, "Overwrite existing executable?", "Build EXE",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        String source = editor.getText();
        run.setEnabled(false);
        build.setEnabled(false);
        console.setText("Building executable...\n");
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                return new NativeBuildService().build(source, target, replace);
            }
            @Override protected void done() {
                try { console.setText(get()); }
                catch (Exception ex) { console.setText(ex.toString()); }
                finally { run.setEnabled(true); build.setEnabled(true); }
            }
        }.execute();
    }

    private JMenuBar createMenu() {
        JMenuBar bar = new JMenuBar();
        JMenu menu = new JMenu("File");
        addItem(menu, "New", KeyEvent.VK_N, () -> {
            if (canDiscard()) load("", null);
        });
        addItem(menu, "Open", KeyEvent.VK_O, this::open);
        addItem(menu, "Save", KeyEvent.VK_S, () -> save(false));
        JMenuItem as = new JMenuItem("Save As");
        as.addActionListener(e -> save(true));
        menu.add(as);
        bar.add(menu);
        return bar;
    }

    private void addItem(JMenu menu, String name, int key, Runnable task) {
        JMenuItem item = new JMenuItem(name);
        item.setAccelerator(KeyStroke.getKeyStroke(
                key, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()
        ));
        item.addActionListener(e -> task.run());
        menu.add(item);
    }

    private void load(String text, Path path) {
        loading = true;
        editor.setText(text);
        editor.setCaretPosition(0);
        loading = false;
        file = path;
        dirty = false;
        title();
        refresh();
    }

    private void title() {
        setTitle("XekromeIDE - " + (file == null ? "Untitled" : file.getFileName())
                + (dirty ? " *" : ""));
    }

    private void changed() {
        if (!loading) {
            dirty = true;
            title();
        }
        SwingUtilities.invokeLater(this::refresh);
    }

    private void refresh() {
        String text = editor.getText();
        int count = text.split("\\R", -1).length;
        StringBuilder lines = new StringBuilder();
        for (int i = 1; i <= count; i++) lines.append(i).append('\n');
        numbers.setText(lines.toString());

        StyledDocument doc = editor.getStyledDocument();
        doc.setCharacterAttributes(0, doc.getLength(), color(Color.BLACK), true);
        Matcher m = syntax.matcher(text);
        while (m.find()) {
            String tok = m.group();
            Color c = tok.startsWith("//") ? new Color(100, 110, 100)
                    : (tok.startsWith("\"") || tok.startsWith("'")) ? new Color(170, 65, 20)
                      : (tok.equals("->") || tok.equals("<-") || tok.equals("@") || tok.equals("$"))
                        ? new Color(130, 50, 150)
                        : new Color(40, 70, 180);
            doc.setCharacterAttributes(m.start(), m.end() - m.start(), color(c), true);
        }
    }

    private AttributeSet color(Color c) {
        SimpleAttributeSet set = new SimpleAttributeSet();
        StyleConstants.setForeground(set, c);
        return set;
    }

    private boolean canDiscard() {
        if (!dirty) return true;
        int choice = JOptionPane.showConfirmDialog(
                this, "Save changes?", "Unsaved file", JOptionPane.YES_NO_CANCEL_OPTION
        );
        return choice == JOptionPane.NO_OPTION
                || (choice == JOptionPane.YES_OPTION && save(false));
    }

    private void open() {
        if (!canDiscard()) return;
        JFileChooser picker = new JFileChooser();
        if (picker.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            Path path = picker.getSelectedFile().toPath();
            load(Files.readString(path), path);
        } catch (Exception e) {
            showError(e);
        }
    }

    private boolean save(boolean choose) {
        Path target = file;
        if (choose || target == null) {
            JFileChooser picker = new JFileChooser();
            if (picker.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return false;
            target = picker.getSelectedFile().toPath();
            if (!target.toString().endsWith(".xecrom")) target = Path.of(target + ".xecrom");
            if (Files.exists(target) && JOptionPane.showConfirmDialog(
                    this, "Overwrite existing file?", "Save", JOptionPane.YES_NO_OPTION
            ) != JOptionPane.YES_OPTION) return false;
        }
        try {
            Files.writeString(target, editor.getText());
            file = target;
            dirty = false;
            title();
            return true;
        } catch (Exception e) {
            showError(e);
            return false;
        }
    }

    private void showError(Exception e) {
        JOptionPane.showMessageDialog(this, e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() ->
                new XekromeIDE(new XecromInterpreter()).setVisible(true)
        );
    }
}