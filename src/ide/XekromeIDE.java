package ide;

import compiler.CompilerService;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.regex.*;

public class XekromeIDE extends JFrame {
    // Dark theme palette
    private static final Color BG_EDITOR   = new Color(30, 30, 46);
    private static final Color BG_GUTTER   = new Color(24, 24, 37);
    private static final Color BG_CONSOLE  = new Color(17, 17, 27);
    private static final Color BG_BAR      = new Color(24, 24, 37);
    private static final Color BORDER_COL  = new Color(49, 50, 68);
    private static final Color FG_TEXT     = new Color(205, 214, 244);
    private static final Color FG_MUTED    = new Color(108, 112, 134);
    private static final Color ACCENT_RUN  = new Color(166, 227, 161);
    private static final Color ACCENT_BLUE = new Color(137, 180, 250);
    private static final Color ACCENT_PURP = new Color(203, 166, 247);
    private static final Color ACCENT_STR  = new Color(166, 227, 161);
    private static final Color ACCENT_NUM  = new Color(250, 179, 135);
    private static final Color ACCENT_OP   = new Color(249, 226, 175);

    private final JTextPane editor = new JTextPane();
    private final JTextArea console = new JTextArea();
    private final JTextArea numbers = new JTextArea(" 1 ");
    private final JButton run = new JButton("Run");
    private final JButton clear = new JButton("Clear");
    private final JLabel statusLabel = new JLabel("Ready");
    private final JLabel cursorLabel = new JLabel("Ln 1, Col 1");

    private Path file;
    private boolean dirty;
    private boolean loading;

    private final Pattern syntax = Pattern.compile(
        "\"(?:[^\"\\\\]|\\\\.)*\"" +
        "|'(?:[^'\\\\]|\\\\.)*'" +
        "|//[^\\r\\n]*" +
        "|->|<-|[@$]" +
        "|\\b(?:agar|nahi_to|jab_tak|iske_liye|rukja|jar_rakh|bapas_kar)\\b" +
        "|\\b(?:shuru|ant|ank|point_me|akshar|sabdh|bda_ank|lamba_ank|khali|" +
        "ek_saman|maan_le|sabke_liye|surakshit|gupt|chap_de|value_le|bool|true|false)\\b" +
        "|\\b[0-9]+(?:\\.[0-9]+)?\\b"
    );

    public XekromeIDE(CompilerService compiler) {
        super("XekromeIDE");
        setSize(980, 660);
        setMinimumSize(new Dimension(640, 420));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        Font mono = new Font(Font.MONOSPACED, Font.PLAIN, 15);
        Font uiFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

        // Editor setup
        editor.setFont(mono);
        editor.setBackground(BG_EDITOR);
        editor.setForeground(FG_TEXT);
        editor.setCaretColor(new Color(245, 224, 220));
        editor.setSelectionColor(new Color(69, 71, 90));
        editor.setSelectedTextColor(FG_TEXT);
        editor.setBorder(new EmptyBorder(10, 12, 10, 12));

        // Gutter setup
        numbers.setFont(mono);
        numbers.setEditable(false);
        numbers.setFocusable(false);
        numbers.setBackground(BG_GUTTER);
        numbers.setForeground(FG_MUTED);
        numbers.setBorder(BorderFactory.createCompoundBorder(
            new MatteBorder(0, 0, 0, 1, BORDER_COL),
            new EmptyBorder(10, 8, 10, 8)
        ));

        // Console setup
        console.setFont(mono);
        console.setEditable(false);
        console.setBackground(BG_CONSOLE);
        console.setForeground(new Color(166, 173, 200));
        console.setCaretColor(FG_TEXT);
        console.setBorder(new EmptyBorder(10, 12, 10, 12));

        JScrollPane codeScroll = new JScrollPane(editor);
        codeScroll.setRowHeaderView(numbers);
        codeScroll.setBorder(BorderFactory.createEmptyBorder());
        codeScroll.getViewport().setBackground(BG_EDITOR);

        JScrollPane consoleScroll = new JScrollPane(console);
        consoleScroll.setBorder(new MatteBorder(1, 0, 0, 0, BORDER_COL));
        consoleScroll.getViewport().setBackground(BG_CONSOLE);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, codeScroll, consoleScroll);
        split.setResizeWeight(0.72);
        split.setDividerSize(5);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setBackground(BORDER_COL);

        // Toolbar
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setBackground(BG_BAR);
        toolbar.setBorder(BorderFactory.createCompoundBorder(
            new MatteBorder(0, 0, 1, 0, BORDER_COL),
            new EmptyBorder(6, 10, 6, 10)
        ));

        JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftBtns.setOpaque(false);

        styleButton(run, ACCENT_RUN, new Color(17, 17, 27), true);
        run.setToolTipText("Run program (Ctrl/Cmd + Enter)");
        styleButton(clear, new Color(49, 50, 68), FG_TEXT, false);
        clear.setToolTipText("Clear console output");

        leftBtns.add(run);
        leftBtns.add(clear);

        JLabel badge = new JLabel("NOVA");
        badge.setFont(uiFont.deriveFont(Font.BOLD, 11f));
        badge.setForeground(FG_MUTED);
        toolbar.add(leftBtns, BorderLayout.WEST);
        toolbar.add(badge, BorderLayout.EAST);

        // Status bar
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(BG_BAR);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
            new MatteBorder(1, 0, 0, 0, BORDER_COL),
            new EmptyBorder(4, 12, 4, 12)
        ));
        statusLabel.setFont(uiFont);
        statusLabel.setForeground(FG_MUTED);
        cursorLabel.setFont(uiFont);
        cursorLabel.setForeground(FG_MUTED);
        statusBar.add(statusLabel, BorderLayout.WEST);
        statusBar.add(cursorLabel, BorderLayout.EAST);

        add(toolbar, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);
        setJMenuBar(createMenu());

        // Listeners
        editor.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { }
        });

        editor.addCaretListener(e -> updateCursor());

        // Ctrl/Cmd + Enter to Run
        int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        editor.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, mask), "runNova");
        editor.getActionMap().put("runNova", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                if (run.isEnabled()) run.doClick();
            }
        });

        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                if (canDiscard()) dispose();
            }
        });

        clear.addActionListener(e -> console.setText(""));

        run.addActionListener(e -> {
            String source = editor.getText();
            run.setEnabled(false);
            statusLabel.setText("Running...");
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
                        statusLabel.setText("Finished");
                    } catch (Exception ex) {
                        console.setText(ex.toString());
                        statusLabel.setText("Error");
                    } finally {
                        run.setEnabled(true);
                    }
                }
            }.execute();
        });

        load("shuru\n    ank x = 10 + 20 * 3\n    chap_de @ \"Result: \" @ x\nant\n", null);
    }

    private void styleButton(JButton btn, Color bg, Color fg, boolean bold) {
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setBorder(new EmptyBorder(6, 14, 6, 14));
        btn.setFont(new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
        statusLabel.setText(path == null ? "New buffer" : "Opened " + path.getFileName());
        updateCursor();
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

    private void updateCursor() {
        int pos = editor.getCaretPosition();
        Element root = editor.getDocument().getDefaultRootElement();
        int line = root.getElementIndex(pos) + 1;
        int col = pos - root.getElement(line - 1).getStartOffset() + 1;
        cursorLabel.setText("Ln " + line + ", Col " + col);
    }

    private void refresh() {
        String text = editor.getText();
        int count = text.split("\\R", -1).length;
        StringBuilder lines = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            lines.append(' ').append(i).append(" \n");
        }
        numbers.setText(lines.toString());

        StyledDocument doc = editor.getStyledDocument();
        doc.setCharacterAttributes(0, doc.getLength(), style(FG_TEXT, false, false), true);

        Matcher m = syntax.matcher(text);
        while (m.find()) {
            String tok = m.group();
            AttributeSet attrs;
            if (tok.startsWith("//")) {
                attrs = style(FG_MUTED, false, true);
            } else if (tok.startsWith("\"") || tok.startsWith("'")) {
                attrs = style(ACCENT_STR, false, false);
            } else if (tok.equals("->") || tok.equals("<-") || tok.equals("@") || tok.equals("$")) {
                attrs = style(ACCENT_OP, true, false);
            } else if (tok.matches("agar|nahi_to|jab_tak|iske_liye|rukja|jar_rakh|bapas_kar")) {
                attrs = style(ACCENT_PURP, true, false);
            } else if (Character.isDigit(tok.charAt(0))) {
                attrs = style(ACCENT_NUM, false, false);
            } else {
                attrs = style(ACCENT_BLUE, true, false);
            }
            doc.setCharacterAttributes(m.start(), m.end() - m.start(), attrs, true);
        }
    }

    private AttributeSet style(Color c, boolean bold, boolean italic) {
        SimpleAttributeSet set = new SimpleAttributeSet();
        StyleConstants.setForeground(set, c);
        StyleConstants.setBold(set, bold);
        StyleConstants.setItalic(set, italic);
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
            if (!target.toString().endsWith(".nova")) target = Path.of(target + ".nova");
            if (Files.exists(target) && JOptionPane.showConfirmDialog(
                this, "Overwrite existing file?", "Save", JOptionPane.YES_NO_OPTION
            ) != JOptionPane.YES_OPTION) return false;
        }
        try {
            Files.writeString(target, editor.getText());
            file = target;
            dirty = false;
            title();
            statusLabel.setText("Saved " + target.getFileName());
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
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }
        SwingUtilities.invokeLater(() ->
            new XekromeIDE(source -> "Mock compiler output").setVisible(true)
        );
    }
}