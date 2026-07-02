package com.example.nicetext;

import javax.swing.*;
import javax.swing.event.CaretEvent;
import javax.swing.event.CaretListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.JTextComponent;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Rectangle2D;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextEditor extends JFrame {
    private enum CpuMode {
        Z80,
        I8080
    }

    private final JTextPane textArea;
    private final JLabel statusLabel;
    private final JLabel instructionInfoLabel;
    private final UndoManager undoManager;
    private final javax.swing.Timer highlightTimer;

    private final Map<String, TimingInfo> timingTable;
    private final List<TimingInfo> timingList;

    private LineNumberView lineNumberView;

    private Path currentFile;
    private boolean modified;
    private boolean syntaxHighlighting;
    private CpuMode cpuMode;

    private SimpleAttributeSet normalStyle;
    private SimpleAttributeSet commentStyle;
    private SimpleAttributeSet stringStyle;
    private SimpleAttributeSet numberStyle;
    private SimpleAttributeSet directiveStyle;
    private SimpleAttributeSet instructionStyle;
    private SimpleAttributeSet registerStyle;
    private SimpleAttributeSet labelStyle;

    private static final String[] EMBEDDED_Z80_TIMING = {
            "ADC A,(HL)    7      1",
            "ADC A,(IX+N)  19     3",
            "ADC A,(IY+N)  19     3",
            "ADC A,r       4      1",
            "ADC A,N       7      2",
            "ADC HL,BC     15     2",
            "ADC HL,DE     15     2",
            "ADC HL,HL     15     2",
            "ADC HL,SP     15     2",

            "ADD A,(HL)    7      1",
            "ADD A,(IX+N)  19     3",
            "ADD A,(IY+N)  19     3",
            "ADD A,r       4      1",
            "ADD A,N       7      2",
            "ADD HL,BC     11     1",
            "ADD HL,DE     11     1",
            "ADD HL,HL     11     1",
            "ADD HL,SP     11     1",
            "ADD IX,BC     15     2",
            "ADD IX,DE     15     2",
            "ADD IX,IX     15     2",
            "ADD IX,SP     15     2",
            "ADD IY,BC     15     2",
            "ADD IY,DE     15     2",
            "ADD IY,IY     15     2",
            "ADD IY,SP     15     2",

            "AND (HL)      7      1",
            "AND (IX+N)    19     3",
            "AND (IY+N)    19     3",
            "AND r         4      1",
            "AND N         7      2",

            "BIT b,(HL)    12     2",
            "BIT b,(IX+N)  20     4",
            "BIT b,(IY+N)  20     4",
            "BIT b,r       8      2",

            "CALL C,NN     17/10  3",
            "CALL M,NN     17/10  3",
            "CALL NC,NN    17/10  3",
            "CALL NN       17     3",
            "CALL NZ,NN    17/10  3",
            "CALL P,NN     17/10  3",
            "CALL PE,NN    17/10  3",
            "CALL PO,NN    17/10  3",
            "CALL Z,NN     17/10  3",

            "CCF           4      1",

            "CP (HL)       7      1",
            "CP (IX+N)     19     3",
            "CP (IY+N)     19     3",
            "CP r          4      1",
            "CP N          7      2",

            "CPD           16     2",
            "CPDR          21/16  2",
            "CPI           16     2",
            "CPIR          21/16  2",
            "CPL           4      1",

            "DAA           4      1",

            "DEC (HL)      11     1",
            "DEC (IX+N)    23     3",
            "DEC (IY+N)    23     3",
            "DEC A         4      1",
            "DEC B         4      1",
            "DEC BC        6      1",
            "DEC C         4      1",
            "DEC D         4      1",
            "DEC DE        6      1",
            "DEC E         4      1",
            "DEC H         4      1",
            "DEC HL        6      1",
            "DEC IX        10     2",
            "DEC IY        10     2",
            "DEC L         4      1",
            "DEC SP        6      1",

            "DI            4      1",
            "DJNZ N        13/8   2",
            "EI            4      1",

            "EX (SP),HL    19     1",
            "EX (SP),IX    23     2",
            "EX (SP),IY    23     2",
            "EX AF,AF'     4      1",
            "EX DE,HL      4      1",
            "EXX           4      1",

            "HALT          4      1",

            "IM 0          8      2",
            "IM 1          8      2",
            "IM 2          8      2",

            "IN A,(C)      12     2",
            "IN A,(N)      11     2",
            "IN B,(C)      12     2",
            "IN C,(C)      12     2",
            "IN D,(C)      12     2",
            "IN E,(C)      12     2",
            "IN H,(C)      12     2",
            "IN L,(C)      12     2",

            "INC (HL)      11     1",
            "INC (IX+N)    23     3",
            "INC (IY+N)    23     3",
            "INC A         4      1",
            "INC B         4      1",
            "INC BC        6      1",
            "INC C         4      1",
            "INC D         4      1",
            "INC DE        6      1",
            "INC E         4      1",
            "INC H         4      1",
            "INC HL        6      1",
            "INC IX        10     2",
            "INC IY        10     2",
            "INC L         4      1",
            "INC SP        6      1",

            "IND           16     2",
            "INDR          21/16  2",
            "INI           16     2",
            "INIR          21/16  2",

            "JP NN         10     3",
            "JP (HL)       4      1",
            "JP (IX)       8      2",
            "JP (IY)       8      2",
            "JP C,NN       10/10  3",
            "JP M,NN       10/10  3",
            "JP NC,NN      10/10  3",
            "JP NZ,NN      10/10  3",
            "JP P,NN       10/10  3",
            "JP PE,NN      10/10  3",
            "JP PO,NN      10/10  3",
            "JP Z,NN       10/10  3",

            "JR N          12     2",
            "JR C,N        12/7   2",
            "JR NC,N       12/7   2",
            "JR NZ,N       12/7   2",
            "JR Z,N        12/7   2",

            "LD (BC),A     7      1",
            "LD (DE),A     7      1",
            "LD (HL),r     7      1",
            "LD (HL),N     10     2",
            "LD (IX+N),r   19     3",
            "LD (IX+N),N   19     4",
            "LD (IY+N),r   19     3",
            "LD (IY+N),N   19     4",
            "LD (NN),A     13     3",
            "LD (NN),BC    20     4",
            "LD (NN),DE    20     4",
            "LD (NN),HL    16     3",
            "LD (NN),IX    20     4",
            "LD (NN),IY    20     4",
            "LD (NN),SP    20     4",

            "LD A,(BC)     7      1",
            "LD A,(DE)     7      1",
            "LD A,(HL)     7      1",
            "LD A,(IX+N)   19     3",
            "LD A,(IY+N)   19     3",
            "LD A,(NN)     13     3",
            "LD A,r        4      1",
            "LD A,I        9      2",
            "LD A,N        7      2",
            "LD A,R        9      2",

            "LD B,(HL)     7      1",
            "LD B,(IX+N)   19     3",
            "LD B,(IY+N)   19     3",
            "LD B,r        4      1",
            "LD B,N        7      2",
            "LD BC,(NN)    20     4",
            "LD BC,NN      10     3",

            "LD C,(HL)     7      1",
            "LD C,(IX+N)   19     3",
            "LD C,(IY+N)   19     3",
            "LD C,r        4      1",
            "LD C,N        7      2",

            "LD D,(HL)     7      1",
            "LD D,(IX+N)   19     3",
            "LD D,(IY+N)   19     3",
            "LD D,r        4      1",
            "LD D,N        7      2",
            "LD DE,(NN)    20     4",
            "LD DE,NN      10     3",

            "LD E,(HL)     7      1",
            "LD E,(IX+N)   19     3",
            "LD E,(IY+N)   19     3",
            "LD E,r        4      1",
            "LD E,N        7      2",

            "LD H,(HL)     7      1",
            "LD H,(IX+N)   19     3",
            "LD H,(IY+N)   19     3",
            "LD H,r        4      1",
            "LD H,N        7      2",
            "LD HL,(NN)    20     3",
            "LD HL,NN      10     3",

            "LD I,A        9      2",

            "LD IX,(NN)    20     4",
            "LD IX,NN      14     4",
            "LD IY,(NN)    20     4",
            "LD IY,NN      14     4",

            "LD L,(HL)     7      1",
            "LD L,(IX+N)   19     3",
            "LD L,(IY+N)   19     3",
            "LD L,r        4      1",
            "LD L,N        7      2",

            "LD R,A        9      2",
            "LD SP,(NN)    20     4",
            "LD SP,HL      6      1",
            "LD SP,IX      10     2",
            "LD SP,IY      10     2",
            "LD SP,NN      10     3",

            "LDD           16     2",
            "LDDR          21/16  2",
            "LDI           16     2",
            "LDIR          21/16  2",

            "NEG           8      2",
            "NOP           4      1",

            "OR (HL)       7      1",
            "OR (IX+N)     19     3",
            "OR (IY+N)     19     3",
            "OR r          4      1",
            "OR N          7      2",

            "OTDR          21/16  2",
            "OTIR          21/16  2",

            "OUT (C),A     12     2",
            "OUT (C),B     12     2",
            "OUT (C),C     12     2",
            "OUT (C),D     12     2",
            "OUT (C),E     12     2",
            "OUT (C),H     12     2",
            "OUT (C),L     12     2",
            "OUT (N),A     11     2",

            "OUTD          16     2",
            "OUTI          16     2",

            "POP AF        10     1",
            "POP BC        10     1",
            "POP DE        10     1",
            "POP HL        10     1",
            "POP IX        14     2",
            "POP IY        14     2",

            "PUSH AF       11     1",
            "PUSH BC       11     1",
            "PUSH DE       11     1",
            "PUSH HL       11     1",
            "PUSH IX       15     2",
            "PUSH IY       15     2",

            "RES b,(HL)    15     2",
            "RES b,(IX+N)  23     4",
            "RES b,(IY+N)  23     4",
            "RES b,r       8      2",

            "RET           10     1",
            "RET C         11/5   1",
            "RET M         11/5   1",
            "RET NC        11/5   1",
            "RET NZ        11/5   1",
            "RET P         11/5   1",
            "RET PE        11/5   1",
            "RET PO        11/5   1",
            "RET Z         11/5   1",
            "RETI          14     2",
            "RETN          14     2",

            "RL (HL)       15     2",
            "RL r          8      2",
            "RL (IX+N)     23     4",
            "RL (IY+N)     23     4",
            "RLA           4      1",

            "RLC (HL)      15     2",
            "RLC (IX+N)    23     4",
            "RLC (IY+N)    23     4",
            "RLC r         8      2",
            "RLCA          4      1",

            "RLD           18     2",

            "RR (HL)       15     2",
            "RR r          8      2",
            "RR (IX+N)     23     4",
            "RR (IY+N)     23     4",
            "RRA           4      1",

            "RRC (HL)      15     2",
            "RRC (IX+N)    23     4",
            "RRC (IY+N)    23     4",
            "RRC r         8      2",
            "RRCA          4      1",

            "RRD           18     2",

            "RST N         11     1",

            "SBC (HL)      7      1",
            "SBC A,(IX+N)  19     3",
            "SBC A,(IY+N)  19     3",
            "SBC A,N       7      2",
            "SBC r         4      1",
            "SBC HL,BC     15     2",
            "SBC HL,DE     15     2",
            "SBC HL,HL     15     2",
            "SBC HL,SP     15     2",

            "SCF           4      1",

            "SET b,(HL)    15     2",
            "SET b,(IX+N)  23     4",
            "SET b,(IY+N)  23     4",
            "SET b,r       8      2",

            "SLA (HL)      15     2",
            "SLA (IX+N)    23     4",
            "SLA (IY+N)    23     4",
            "SLA r         8      2",

            "SRA (HL)      15     2",
            "SRA (IX+N)    23     4",
            "SRA (IY+N)    23     4",
            "SRA r         8      2",

            "SRL (HL)      15     2",
            "SRL (IX+N)    23     4",
            "SRL (IY+N)    23     4",
            "SRL r         8      2",

            "SUB (HL)      7      1",
            "SUB (IX+N)    19     3",
            "SUB (IY+N)    19     3",
            "SUB r         4      1",
            "SUB N         7      2",

            "XOR (HL)      7      1",
            "XOR (IX+N)    19     3",
            "XOR (IY+N)    19     3",
            "XOR r         4      1",
            "XOR N         7      2"
    };

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }

            TextEditor editor = new TextEditor();
            editor.setVisible(true);
        });
    }

    public TextEditor() {
        super("Untitled - Swing Text Editor");

        this.cpuMode = CpuMode.Z80;
        this.textArea = new JTextPane();
        this.statusLabel = new JLabel("Line 1, Column 1");
        this.instructionInfoLabel = new JLabel("Timing: -");
        this.undoManager = new UndoManager();

        this.timingTable = new HashMap<>();
        this.timingList = new ArrayList<>();

        this.highlightTimer = new javax.swing.Timer(250, event -> highlightSyntax());
        this.highlightTimer.setRepeats(false);

        configureWindow();
        configureStyles();
        configureTextArea();
        configureLayout();

        loadTimingTable();

        setJMenuBar(createMenuBar());
        updateTitle();
        updateStatus();
        updateInstructionInfo();
        scheduleHighlight();
    }

    private void configureWindow() {
        setSize(1100, 720);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exitApplication();
            }
        });
    }

    private void configureStyles() {
        normalStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(normalStyle, new Color(30, 30, 30));

        commentStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(commentStyle, new Color(120, 120, 120));
        StyleConstants.setItalic(commentStyle, true);

        stringStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(stringStyle, new Color(0, 128, 0));

        numberStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(numberStyle, new Color(180, 90, 0));

        directiveStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(directiveStyle, new Color(128, 0, 160));
        StyleConstants.setBold(directiveStyle, true);

        instructionStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(instructionStyle, new Color(0, 70, 180));
        StyleConstants.setBold(instructionStyle, true);

        registerStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(registerStyle, new Color(160, 60, 0));
        StyleConstants.setBold(registerStyle, true);

        labelStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(labelStyle, new Color(150, 0, 0));
        StyleConstants.setBold(labelStyle, true);
    }

    private void configureTextArea() {
        textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        textArea.setMargin(new Insets(4, 4, 4, 4));

        textArea.getDocument().addUndoableEditListener(event -> {
            if (!syntaxHighlighting) {
                undoManager.addEdit(event.getEdit());
            }
        });

        textArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                documentChangedByUser();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                documentChangedByUser();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                if (!syntaxHighlighting) {
                    documentChangedByUser();
                }
            }
        });

        textArea.addCaretListener(event -> {
            updateStatus();
            updateInstructionInfo();
        });
    }

    private void documentChangedByUser() {
        if (!syntaxHighlighting) {
            markModified();
            scheduleHighlight();
            updateInstructionInfo();
        }
    }

    private void configureLayout() {
        JScrollPane scrollPane = new JScrollPane(textArea);

        lineNumberView = new LineNumberView(textArea);
        scrollPane.setRowHeaderView(lineNumberView);

        add(scrollPane, BorderLayout.CENTER);

        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        statusPanel.add(statusLabel, BorderLayout.WEST);
        statusPanel.add(instructionInfoLabel, BorderLayout.EAST);

        add(statusPanel, BorderLayout.SOUTH);
    }

    private JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        menuBar.add(createFileMenu());
        menuBar.add(createEditMenu());
        menuBar.add(createViewMenu());

        return menuBar;
    }

    private JMenu createFileMenu() {
        JMenu fileMenu = new JMenu("File");

        fileMenu.add(menuItem("New", KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK, event -> newFile()));
        fileMenu.add(menuItem("Open...", KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK, event -> openFile()));
        fileMenu.addSeparator();
        fileMenu.add(menuItem("Save", KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK, event -> saveFile()));
        fileMenu.add(menuItem("Save As...", KeyEvent.VK_S,
                InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK,
                event -> saveFileAs()));
        fileMenu.addSeparator();
        fileMenu.add(menuItem("Exit", KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK, event -> exitApplication()));

        return fileMenu;
    }

    private JMenu createEditMenu() {
        JMenu editMenu = new JMenu("Edit");

        editMenu.add(menuItem("Undo", KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK, event -> undo()));
        editMenu.add(menuItem("Redo", KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK, event -> redo()));
        editMenu.addSeparator();

        editMenu.add(menuItem("Cut", KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK, event -> textArea.cut()));
        editMenu.add(menuItem("Copy", KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK, event -> textArea.copy()));
        editMenu.add(menuItem("Paste", KeyEvent.VK_V, InputEvent.CTRL_DOWN_MASK, event -> textArea.paste()));
        editMenu.add(menuItem("Select All", KeyEvent.VK_A, InputEvent.CTRL_DOWN_MASK, event -> textArea.selectAll()));
        editMenu.addSeparator();

        editMenu.add(menuItem("Find...", KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK, event -> showFindDialog()));
        editMenu.add(menuItem("Replace...", KeyEvent.VK_H, InputEvent.CTRL_DOWN_MASK, event -> showReplaceDialog()));

        return editMenu;
    }

    private JMenu createViewMenu() {
        JMenu viewMenu = new JMenu("View");

        JMenu cpuMenu = new JMenu("CPU Syntax / Timing");

        JRadioButtonMenuItem z80Item = new JRadioButtonMenuItem("Z80 / WLA-DX", true);
        JRadioButtonMenuItem i8080Item = new JRadioButtonMenuItem("Intel 8080");

        ButtonGroup cpuGroup = new ButtonGroup();
        cpuGroup.add(z80Item);
        cpuGroup.add(i8080Item);

        z80Item.addActionListener(event -> setCpuMode(CpuMode.Z80));
        i8080Item.addActionListener(event -> setCpuMode(CpuMode.I8080));

        cpuMenu.add(z80Item);
        cpuMenu.add(i8080Item);

        JMenuItem refreshHighlightItem = new JMenuItem("Refresh Syntax Highlighting");
        refreshHighlightItem.addActionListener(event -> scheduleHighlight());

        viewMenu.add(cpuMenu);
        viewMenu.add(refreshHighlightItem);

        return viewMenu;
    }

    private void setCpuMode(CpuMode mode) {
        this.cpuMode = mode;
        loadTimingTable();
        updateInstructionInfo();
        scheduleHighlight();
    }

    private JMenuItem menuItem(String text, int keyCode, int modifiers, ActionListener listener) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(listener);

        if (keyCode != 0) {
            item.setAccelerator(KeyStroke.getKeyStroke(keyCode, modifiers));
        }

        return item;
    }

    private void newFile() {
        if (!confirmDiscardUnsavedChanges()) {
            return;
        }

        textArea.setText("");
        currentFile = null;
        undoManager.discardAllEdits();
        setModified(false);
        updateStatus();
        updateInstructionInfo();
        scheduleHighlight();
    }

    private void openFile() {
        if (!confirmDiscardUnsavedChanges()) {
            return;
        }

        JFileChooser chooser = new JFileChooser();

        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path file = chooser.getSelectedFile().toPath();

        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);

            textArea.setText(content);
            textArea.setCaretPosition(0);

            currentFile = file;
            undoManager.discardAllEdits();
            setModified(false);
            updateStatus();
            updateInstructionInfo();
            scheduleHighlight();
        } catch (IOException exception) {
            showError("Could not open file:\n" + exception.getMessage());
        }
    }

    private boolean saveFile() {
        if (currentFile == null) {
            return saveFileAs();
        }

        try {
            Files.writeString(currentFile, textArea.getText(), StandardCharsets.UTF_8);
            setModified(false);
            return true;
        } catch (IOException exception) {
            showError("Could not save file:\n" + exception.getMessage());
            return false;
        }
    }

    private boolean saveFileAs() {
        JFileChooser chooser = new JFileChooser();

        if (currentFile != null) {
            chooser.setSelectedFile(currentFile.toFile());
        }

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return false;
        }

        currentFile = chooser.getSelectedFile().toPath();
        return saveFile();
    }

    private void exitApplication() {
        if (confirmDiscardUnsavedChanges()) {
            dispose();
        }
    }

    private boolean confirmDiscardUnsavedChanges() {
        if (!modified) {
            return true;
        }

        int result = JOptionPane.showConfirmDialog(
                this,
                "The current document has unsaved changes.\nDo you want to save them?",
                "Unsaved Changes",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (result == JOptionPane.CANCEL_OPTION || result == JOptionPane.CLOSED_OPTION) {
            return false;
        }

        if (result == JOptionPane.YES_OPTION) {
            return saveFile();
        }

        return true;
    }

    private void undo() {
        try {
            if (undoManager.canUndo()) {
                undoManager.undo();
                scheduleHighlight();
                updateInstructionInfo();
            }
        } catch (CannotUndoException exception) {
            showError("Undo failed:\n" + exception.getMessage());
        }
    }

    private void redo() {
        try {
            if (undoManager.canRedo()) {
                undoManager.redo();
                scheduleHighlight();
                updateInstructionInfo();
            }
        } catch (CannotRedoException exception) {
            showError("Redo failed:\n" + exception.getMessage());
        }
    }

    private void showFindDialog() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        JTextField searchField = new JTextField(30);
        JCheckBox matchCaseBox = new JCheckBox("Match case");

        panel.add(new JLabel("Find:"), BorderLayout.NORTH);
        panel.add(searchField, BorderLayout.CENTER);
        panel.add(matchCaseBox, BorderLayout.SOUTH);

        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                "Find",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result == JOptionPane.OK_OPTION) {
            findNext(searchField.getText(), matchCaseBox.isSelected());
        }
    }

    private void showReplaceDialog() {
        JTextField findField = new JTextField(30);
        JTextField replaceField = new JTextField(30);
        JCheckBox matchCaseBox = new JCheckBox("Match case");

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints constraints = new GridBagConstraints();

        constraints.insets = new Insets(4, 4, 4, 4);
        constraints.anchor = GridBagConstraints.WEST;

        constraints.gridx = 0;
        constraints.gridy = 0;
        panel.add(new JLabel("Find:"), constraints);

        constraints.gridx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        panel.add(findField, constraints);

        constraints.gridx = 0;
        constraints.gridy = 1;
        constraints.fill = GridBagConstraints.NONE;
        panel.add(new JLabel("Replace with:"), constraints);

        constraints.gridx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        panel.add(replaceField, constraints);

        constraints.gridx = 1;
        constraints.gridy = 2;
        constraints.fill = GridBagConstraints.NONE;
        panel.add(matchCaseBox, constraints);

        Object[] options = {"Replace Next", "Replace All", "Cancel"};

        int result = JOptionPane.showOptionDialog(
                this,
                panel,
                "Replace",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]
        );

        String findText = findField.getText();
        String replacement = replaceField.getText();
        boolean matchCase = matchCaseBox.isSelected();

        if (findText.isEmpty()) {
            return;
        }

        if (result == 0) {
            replaceNext(findText, replacement, matchCase);
        } else if (result == 1) {
            replaceAll(findText, replacement, matchCase);
        }

        scheduleHighlight();
        updateInstructionInfo();
    }

    private boolean findNext(String needle, boolean matchCase) {
        if (needle == null || needle.isEmpty()) {
            return false;
        }

        String text = textArea.getText();
        String source = matchCase ? text : text.toLowerCase();
        String target = matchCase ? needle : needle.toLowerCase();

        int start = textArea.getSelectionEnd();
        int index = source.indexOf(target, start);

        if (index < 0 && start > 0) {
            index = source.indexOf(target, 0);
        }

        if (index >= 0) {
            textArea.requestFocusInWindow();
            textArea.select(index, index + needle.length());
            return true;
        }

        Toolkit.getDefaultToolkit().beep();

        JOptionPane.showMessageDialog(
                this,
                "Text not found.",
                "Find",
                JOptionPane.INFORMATION_MESSAGE
        );

        return false;
    }

    private void replaceNext(String needle, String replacement, boolean matchCase) {
        String selected = textArea.getSelectedText();

        if (selected != null) {
            boolean selectedMatches = matchCase
                    ? selected.equals(needle)
                    : selected.equalsIgnoreCase(needle);

            if (selectedMatches) {
                textArea.replaceSelection(replacement);
                scheduleHighlight();
                updateInstructionInfo();
                return;
            }
        }

        if (findNext(needle, matchCase)) {
            textArea.replaceSelection(replacement);
            scheduleHighlight();
            updateInstructionInfo();
        }
    }

    private void replaceAll(String needle, String replacement, boolean matchCase) {
        String original = textArea.getText();

        if (original.isEmpty()) {
            return;
        }

        String source = matchCase ? original : original.toLowerCase();
        String target = matchCase ? needle : needle.toLowerCase();

        StringBuilder result = new StringBuilder();
        int index = 0;
        int matchCount = 0;

        while (true) {
            int found = source.indexOf(target, index);

            if (found < 0) {
                result.append(original.substring(index));
                break;
            }

            result.append(original, index, found);
            result.append(replacement);

            index = found + needle.length();
            matchCount++;
        }

        if (matchCount > 0) {
            textArea.setText(result.toString());
            scheduleHighlight();
            updateInstructionInfo();

            JOptionPane.showMessageDialog(
                    this,
                    "Replaced " + matchCount + " occurrence(s).",
                    "Replace All",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } else {
            Toolkit.getDefaultToolkit().beep();

            JOptionPane.showMessageDialog(
                    this,
                    "Text not found.",
                    "Replace All",
                    JOptionPane.INFORMATION_MESSAGE
            );
        }
    }

    private void scheduleHighlight() {
        highlightTimer.restart();
    }

    private void highlightSyntax() {
        StyledDocument document = textArea.getStyledDocument();
        String text = textArea.getText();

        syntaxHighlighting = true;

        try {
            int caretPosition = textArea.getCaretPosition();

            document.setCharacterAttributes(0, text.length(), normalStyle, true);

            applyRegex(document, text,
                    "(?i)(\\$[0-9a-f]+|%[01]+|0x[0-9a-f]+|0b[01]+|\\b[0-9a-f]+h\\b|\\b[0-9]+\\b)",
                    numberStyle);

            applyRegex(document, text,
                    "(?im)^\\s*[a-z_.$@][a-z0-9_.$@]*:",
                    labelStyle);

            applyRegex(document, text,
                    "(?i)\\.(8bit|16bit|24bit|db|dw|ds|org|bank|slot|section|ends|define|def|equ|include|incbin|macro|endm|if|ifdef|ifndef|else|endif|enum|ende|memorymap|endme|rombankmap|rombanks|rombanksize|ramsection|struct|union|repeat|rept|endr|export|base|align|asc|ascii|asciitable|ascstr|hex|bits|endbits)\\b",
                    directiveStyle);

            if (cpuMode == CpuMode.Z80) {
                applyRegex(document, text,
                        "(?i)\\b(adc|add|and|bit|call|ccf|cp|cpd|cpdr|cpi|cpir|cpl|daa|dec|di|djnz|ei|ex|exx|halt|im|in|inc|ind|indr|ini|inir|jp|jr|ld|ldd|lddr|ldi|ldir|neg|nop|or|otdr|otir|out|outd|outi|pop|push|res|ret|reti|retn|rl|rla|rlc|rlca|rld|rr|rra|rrc|rrca|rrd|rst|sbc|scf|set|sla|sll|sra|srl|sub|xor)\\b",
                        instructionStyle);

                applyRegex(document, text,
                        "(?i)\\b(a|b|c|d|e|h|l|af|bc|de|hl|ix|iy|sp|pc|i|r|ixh|ixl|iyh|iyl|nz|z|nc|po|pe|p|m)\\b",
                        registerStyle);
            } else {
                applyRegex(document, text,
                        "(?i)\\b(aci|adc|add|adi|ana|ani|call|cc|cm|cma|cmc|cmp|cnc|cnz|cp|cpe|cpi|cpo|cz|daa|dad|dcr|dcx|di|ei|hlt|in|inr|inx|jc|jm|jmp|jnc|jnz|jp|jpe|jpo|jz|lda|ldax|lhld|lxi|mov|mvi|nop|ora|ori|out|pchl|pop|push|ral|rar|rc|ret|rlc|rm|rnc|rnz|rp|rpe|rpo|rrc|rst|rz|sbb|sbi|shld|sphl|sta|stax|stc|sub|sui|xchg|xra|xri|xthl)\\b",
                        instructionStyle);

                applyRegex(document, text,
                        "(?i)\\b(a|b|c|d|e|h|l|m|psw|sp)\\b",
                        registerStyle);
            }

            applyRegex(document, text, "\"([^\"\\\\]|\\\\.)*\"", stringStyle);
            applyRegex(document, text, "'([^'\\\\]|\\\\.)*'", stringStyle);
            applyRegex(document, text, ";[^\\r\\n]*", commentStyle);

            int safeCaret = Math.min(caretPosition, document.getLength());
            textArea.setCaretPosition(safeCaret);
        } finally {
            syntaxHighlighting = false;
        }
    }

    private void applyRegex(StyledDocument document, String text, String regex, SimpleAttributeSet style) {
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(text);

        while (matcher.find()) {
            document.setCharacterAttributes(
                    matcher.start(),
                    matcher.end() - matcher.start(),
                    style,
                    false
            );
        }
    }

    private static final class TimingInfo {
        final String mnemonic;
        final String normalizedMnemonic;
        final String clocks;
        final String size;

        TimingInfo(String mnemonic, String normalizedMnemonic, String clocks, String size) {
            this.mnemonic = mnemonic;
            this.normalizedMnemonic = normalizedMnemonic;
            this.clocks = clocks;
            this.size = size;
        }
    }

    private static final class TimingTotals {
        int knownInstructions;
        int unknownInstructions;
        int totalBytes;
        int minClocks;
        int maxClocks;
        boolean hasVariableTiming;
    }

    private static final class ClockPair {
        final int minClocks;
        final int maxClocks;
        final boolean variable;

        ClockPair(int minClocks, int maxClocks, boolean variable) {
            this.minClocks = minClocks;
            this.maxClocks = maxClocks;
            this.variable = variable;
        }
    }

    private void loadTimingTable() {
        timingTable.clear();
        timingList.clear();

        if (cpuMode == CpuMode.Z80) {
            loadZ80TimingTable();
        } else {
            load8080TimingTable();
        }

        instructionInfoLabel.setText(cpuModeLabel() + ": timing table loaded (" + timingList.size() + " entries)");
    }

    private String cpuModeLabel() {
        return cpuMode == CpuMode.Z80 ? "Z80" : "8080";
    }

    private void addTiming(String mnemonic, String clocks, String size) {
        String normalized = normalizeInstruction(mnemonic);

        if (normalized.isEmpty()) {
            return;
        }

        TimingInfo info = new TimingInfo(mnemonic, normalized, clocks, size);
        timingTable.put(normalized, info);
        timingList.add(info);
    }

    private void loadZ80TimingTable() {
        Pattern rowPattern = Pattern.compile(
                "^\\s*([A-Z][A-Z0-9' (),+\\-]+?)\\s+([0-9]+(?:/[0-9]+)?)\\s+([0-9]+).*$"
        );

        for (String line : EMBEDDED_Z80_TIMING) {
            Matcher matcher = rowPattern.matcher(line.trim());

            if (matcher.matches()) {
                addTiming(matcher.group(1).trim(), matcher.group(2).trim(), matcher.group(3).trim());
            }
        }
    }

    private void load8080TimingTable() {
        String[] regs = {"A", "B", "C", "D", "E", "H", "L", "M"};
        String[] rp = {"B", "D", "H", "SP"};
        String[] rpStack = {"B", "D", "H", "PSW"};
        String[] condJ = {"NZ", "Z", "NC", "C", "PO", "PE", "P", "M"};

        addTiming("NOP", "4", "1");
        addTiming("HLT", "7", "1");

        for (String d : regs) {
            for (String s : regs) {
                if (d.equals("M") && s.equals("M")) {
                    continue;
                }

                String clocks = d.equals("M") || s.equals("M") ? "7" : "5";
                addTiming("MOV " + d + "," + s, clocks, "1");
            }
        }

        for (String r : regs) {
            addTiming("MVI " + r + ",N", r.equals("M") ? "10" : "7", "2");
        }

        for (String p : rp) {
            addTiming("LXI " + p + ",NN", "10", "3");
            addTiming("INX " + p, "5", "1");
            addTiming("DCX " + p, "5", "1");
            addTiming("DAD " + p, "10", "1");
        }

        addTiming("LDA NN", "13", "3");
        addTiming("STA NN", "13", "3");
        addTiming("LHLD NN", "16", "3");
        addTiming("SHLD NN", "16", "3");
        addTiming("LDAX B", "7", "1");
        addTiming("LDAX D", "7", "1");
        addTiming("STAX B", "7", "1");
        addTiming("STAX D", "7", "1");
        addTiming("XCHG", "5", "1");

        String[] aluRegOps = {"ADD", "ADC", "SUB", "SBB", "ANA", "XRA", "ORA", "CMP"};
        String[] aluImmOps = {"ADI", "ACI", "SUI", "SBI", "ANI", "XRI", "ORI", "CPI"};

        for (String op : aluRegOps) {
            for (String r : regs) {
                addTiming(op + " " + r, r.equals("M") ? "7" : "4", "1");
            }
        }

        for (String op : aluImmOps) {
            addTiming(op + " N", "7", "2");
        }

        for (String r : regs) {
            addTiming("INR " + r, r.equals("M") ? "10" : "5", "1");
            addTiming("DCR " + r, r.equals("M") ? "10" : "5", "1");
        }

        addTiming("DAA", "4", "1");
        addTiming("CMA", "4", "1");
        addTiming("CMC", "4", "1");
        addTiming("STC", "4", "1");
        addTiming("RLC", "4", "1");
        addTiming("RRC", "4", "1");
        addTiming("RAL", "4", "1");
        addTiming("RAR", "4", "1");

        addTiming("JMP NN", "10", "3");
        for (String c : condJ) {
            addTiming("J" + c + " NN", "10", "3");
        }

        addTiming("CALL NN", "17", "3");
        for (String c : condJ) {
            addTiming("C" + c + " NN", "17/11", "3");
        }

        addTiming("RET", "10", "1");
        for (String c : condJ) {
            addTiming("R" + c + "", "11/5", "1");
        }

        for (int i = 0; i <= 7; i++) {
            addTiming("RST N", "11", "1");
        }

        addTiming("PCHL", "5", "1");

        for (String p : rpStack) {
            addTiming("PUSH " + p, "11", "1");
            addTiming("POP " + p, "10", "1");
        }

        addTiming("XTHL", "18", "1");
        addTiming("SPHL", "5", "1");
        addTiming("IN N", "10", "2");
        addTiming("OUT N", "10", "2");
        addTiming("EI", "4", "1");
        addTiming("DI", "4", "1");
    }

    private void updateInstructionInfo() {
        if (textArea.getSelectionStart() != textArea.getSelectionEnd()) {
            updateSelectedInstructionInfo();
            return;
        }

        String line = getCurrentLineText();
        String normalized = normalizeInstruction(line);

        if (normalized.isEmpty()) {
            instructionInfoLabel.setText(cpuModeLabel() + ": -");
            return;
        }

        TimingInfo info = findTimingInfo(normalized);

        if (info == null) {
            instructionInfoLabel.setText(cpuModeLabel() + ": unknown");
            return;
        }

        instructionInfoLabel.setText(
                cpuModeLabel() + ": " + info.clocks + " T, "
                        + info.size + " byte(s), "
                        + info.mnemonic
        );
    }

    private void updateSelectedInstructionInfo() {
        TimingTotals totals = calculateSelectedTimingTotals();

        if (totals.knownInstructions == 0 && totals.unknownInstructions == 0) {
            instructionInfoLabel.setText(cpuModeLabel() + ": -");
            return;
        }

        StringBuilder text = new StringBuilder();

        text.append(cpuModeLabel());
        text.append(" selection: ");
        text.append(totals.knownInstructions);
        text.append(" instr, ");

        if (totals.hasVariableTiming) {
            text.append(totals.maxClocks);
            text.append("/");
            text.append(totals.minClocks);
            text.append(" T max/min, ");
        } else {
            text.append(totals.maxClocks);
            text.append(" T, ");
        }

        text.append(totals.totalBytes);
        text.append(" byte(s)");

        if (totals.unknownInstructions > 0) {
            text.append(", ");
            text.append(totals.unknownInstructions);
            text.append(" unknown");
        }

        instructionInfoLabel.setText(text.toString());
    }

    private TimingTotals calculateSelectedTimingTotals() {
        TimingTotals totals = new TimingTotals();

        try {
            int selectionStart = textArea.getSelectionStart();
            int selectionEnd = textArea.getSelectionEnd();

            if (selectionStart == selectionEnd) {
                return totals;
            }

            Element root = textArea.getDocument().getDefaultRootElement();

            int startLine = root.getElementIndex(selectionStart);
            int endOffsetForLine = Math.max(selectionStart, selectionEnd - 1);
            int endLine = root.getElementIndex(endOffsetForLine);

            for (int line = startLine; line <= endLine; line++) {
                Element lineElement = root.getElement(line);

                int start = lineElement.getStartOffset();
                int end = lineElement.getEndOffset();

                String lineText = textArea.getDocument().getText(start, end - start);
                String normalized = normalizeInstruction(lineText);

                if (normalized.isEmpty()) {
                    continue;
                }

                TimingInfo info = findTimingInfo(normalized);

                if (info == null) {
                    totals.unknownInstructions++;
                    continue;
                }

                addTimingInfoToTotals(totals, info);
            }
        } catch (Exception exception) {
            totals.unknownInstructions++;
        }

        return totals;
    }

    private void addTimingInfoToTotals(TimingTotals totals, TimingInfo info) {
        totals.knownInstructions++;

        try {
            totals.totalBytes += Integer.parseInt(info.size);
        } catch (NumberFormatException exception) {
            totals.unknownInstructions++;
        }

        ClockPair clocks = parseClockPair(info.clocks);

        totals.minClocks += clocks.minClocks;
        totals.maxClocks += clocks.maxClocks;

        if (clocks.variable) {
            totals.hasVariableTiming = true;
        }
    }

    private ClockPair parseClockPair(String clockText) {
        if (clockText == null) {
            return new ClockPair(0, 0, false);
        }

        String cleaned = clockText.trim();

        if (cleaned.indexOf('/') >= 0) {
            String[] parts = cleaned.split("/");

            if (parts.length == 2) {
                try {
                    int first = Integer.parseInt(parts[0].trim());
                    int second = Integer.parseInt(parts[1].trim());

                    int min = Math.min(first, second);
                    int max = Math.max(first, second);

                    return new ClockPair(min, max, true);
                } catch (NumberFormatException exception) {
                    return new ClockPair(0, 0, false);
                }
            }
        }

        try {
            int clocks = Integer.parseInt(cleaned);
            return new ClockPair(clocks, clocks, false);
        } catch (NumberFormatException exception) {
            return new ClockPair(0, 0, false);
        }
    }

    private TimingInfo findTimingInfo(String normalized) {
        TimingInfo exact = timingTable.get(normalized);

        if (exact != null) {
            return exact;
        }

        for (TimingInfo info : timingList) {
            if (normalized.equals(info.normalizedMnemonic)) {
                return info;
            }
        }

        return null;
    }

    private String getCurrentLineText() {
        try {
            int caret = textArea.getCaretPosition();
            Element root = textArea.getDocument().getDefaultRootElement();
            int line = root.getElementIndex(caret);

            int start = root.getElement(line).getStartOffset();
            int end = root.getElement(line).getEndOffset();

            return textArea.getDocument().getText(start, end - start);
        } catch (Exception exception) {
            return "";
        }
    }

    private String normalizeInstruction(String line) {
        if (line == null) {
            return "";
        }

        String s = line;

        int commentIndex = s.indexOf(';');
        if (commentIndex >= 0) {
            s = s.substring(0, commentIndex);
        }

        s = s.trim();

        if (s.isEmpty()) {
            return "";
        }

        int colonIndex = s.indexOf(':');
        if (colonIndex >= 0) {
            s = s.substring(colonIndex + 1).trim();
        }

        if (s.isEmpty()) {
            return "";
        }

        if (s.startsWith(".")) {
            return "";
        }

        s = s.toUpperCase(Locale.ROOT);

        s = s.replace('\t', ' ');
        s = s.replaceAll("\\s+", " ");
        s = s.replaceAll("\\s*,\\s*", ",");
        s = s.replaceAll("\\s*\\(\\s*", "(");
        s = s.replaceAll("\\s*\\)\\s*", ")");
        s = s.trim();

        if (cpuMode == CpuMode.Z80) {
            return normalizeZ80Instruction(s);
        }

        return normalize8080Instruction(s);
    }

    private String normalizeNumberTokens(String s) {
        s = s.replaceAll("\\$[0-9A-F]+", "N");
        s = s.replaceAll("0X[0-9A-F]+", "N");
        s = s.replaceAll("%[01]+", "N");
        s = s.replaceAll("0B[01]+", "N");
        s = s.replaceAll("\\b[0-9A-F]+H\\b", "N");
        s = s.replaceAll("\\b[0-9]+\\b", "N");
        return s;
    }

    private String normalizeZ80Instruction(String s) {
        s = s.replaceAll("\\(IX[+\\-][^\\)]*\\)", "(IX+N)");
        s = s.replaceAll("\\(IY[+\\-][^\\)]*\\)", "(IY+N)");

        s = normalizeNumberTokens(s);

        s = normalizeZ80AddressOperand(s);
        s = normalizeZ80BitOperand(s);
        s = normalizeZ80Branch(s);
        s = normalizeZ80RegisterOperand(s);
        s = normalizeZ80ImmediateOperand(s);

        return s;
    }

    private String normalizeZ80AddressOperand(String s) {
        s = s.replaceAll("^LD (BC|DE|HL|SP|IX|IY),N$", "LD $1,NN");
        s = s.replaceAll("^LD \\(N\\),", "LD (NN),");
        s = s.replaceAll(",\\(N\\)$", ",(NN)");
        return s;
    }

    private String normalizeZ80BitOperand(String s) {
        s = s.replaceAll("^(BIT|SET|RES) N,", "$1 b,");
        return s;
    }

    private String normalizeZ80Branch(String s) {
        s = s.replaceAll("^JR ([A-Z]+),.*$", "JR $1,N");
        s = s.replaceAll("^JR .*$", "JR N");
        s = s.replaceAll("^DJNZ .*$", "DJNZ N");

        s = s.replaceAll("^JP ([A-Z]+),.*$", "JP $1,NN");
        s = s.replaceAll("^JP (?!\\().+$", "JP NN");

        s = s.replaceAll("^CALL ([A-Z]+),.*$", "CALL $1,NN");
        s = s.replaceAll("^CALL .+$", "CALL NN");

        s = s.replaceAll("^RST .+$", "RST N");

        return s;
    }

    private String normalizeZ80ImmediateOperand(String s) {
        String r8 = "(A|B|C|D|E|H|L)";

        s = s.replaceAll("^LD " + r8 + ",(?!\\().+$", "LD $1,N");

        s = s.replaceAll("^ADC A,(?!\\().+$", "ADC A,N");
        s = s.replaceAll("^ADD A,(?!\\().+$", "ADD A,N");
        s = s.replaceAll("^AND (?!\\().+$", "AND N");
        s = s.replaceAll("^CP (?!\\().+$", "CP N");
        s = s.replaceAll("^OR (?!\\().+$", "OR N");
        s = s.replaceAll("^SBC A,(?!\\().+$", "SBC A,N");
        s = s.replaceAll("^SUB (?!\\().+$", "SUB N");
        s = s.replaceAll("^XOR (?!\\().+$", "XOR N");

        return s;
    }

    private String normalizeZ80RegisterOperand(String s) {
        String r = "(A|B|C|D|E|H|L)";

        s = s.replaceAll("^ADC A," + r + "$", "ADC A,r");
        s = s.replaceAll("^ADD A," + r + "$", "ADD A,r");
        s = s.replaceAll("^AND " + r + "$", "AND r");
        s = s.replaceAll("^CP " + r + "$", "CP r");
        s = s.replaceAll("^OR " + r + "$", "OR r");
        s = s.replaceAll("^SBC A," + r + "$", "SBC r");
        s = s.replaceAll("^SBC " + r + "$", "SBC r");
        s = s.replaceAll("^SUB " + r + "$", "SUB r");
        s = s.replaceAll("^XOR " + r + "$", "XOR r");

        s = s.replaceAll("^LD A," + r + "$", "LD A,r");
        s = s.replaceAll("^LD B," + r + "$", "LD B,r");
        s = s.replaceAll("^LD C," + r + "$", "LD C,r");
        s = s.replaceAll("^LD D," + r + "$", "LD D,r");
        s = s.replaceAll("^LD E," + r + "$", "LD E,r");
        s = s.replaceAll("^LD H," + r + "$", "LD H,r");
        s = s.replaceAll("^LD L," + r + "$", "LD L,r");

        s = s.replaceAll("^LD \\(HL\\)," + r + "$", "LD (HL),r");
        s = s.replaceAll("^LD \\(IX\\+N\\)," + r + "$", "LD (IX+N),r");
        s = s.replaceAll("^LD \\(IY\\+N\\)," + r + "$", "LD (IY+N),r");

        s = s.replaceAll("^BIT b," + r + "$", "BIT b,r");
        s = s.replaceAll("^SET b," + r + "$", "SET b,r");
        s = s.replaceAll("^RES b," + r + "$", "RES b,r");

        s = s.replaceAll("^RL " + r + "$", "RL r");
        s = s.replaceAll("^RLC " + r + "$", "RLC r");
        s = s.replaceAll("^RR " + r + "$", "RR r");
        s = s.replaceAll("^RRC " + r + "$", "RRC r");
        s = s.replaceAll("^SLA " + r + "$", "SLA r");
        s = s.replaceAll("^SRA " + r + "$", "SRA r");
        s = s.replaceAll("^SRL " + r + "$", "SRL r");

        s = s.replaceAll("^SBC A,\\(HL\\)$", "SBC (HL)");
        s = s.replaceAll("^SBC A,\\(IX\\+N\\)$", "SBC A,(IX+N)");
        s = s.replaceAll("^SBC A,\\(IY\\+N\\)$", "SBC A,(IY+N)");

        return s;
    }

    private String normalize8080Instruction(String s) {
        s = normalizeNumberTokens(s);

        s = s.replaceAll("^JMP .+$", "JMP NN");
        s = s.replaceAll("^J(NZ|Z|NC|C|PO|PE|P|M) .+$", "J$1 NN");

        s = s.replaceAll("^CALL .+$", "CALL NN");
        s = s.replaceAll("^C(NZ|Z|NC|C|PO|PE|P|M) .+$", "C$1 NN");

        s = s.replaceAll("^RST .+$", "RST N");

        s = s.replaceAll("^LDA .+$", "LDA NN");
        s = s.replaceAll("^STA .+$", "STA NN");
        s = s.replaceAll("^LHLD .+$", "LHLD NN");
        s = s.replaceAll("^SHLD .+$", "SHLD NN");

        s = s.replaceAll("^LXI (B|D|H|SP),.+$", "LXI $1,NN");
        s = s.replaceAll("^MVI (A|B|C|D|E|H|L|M),.+$", "MVI $1,N");

        s = s.replaceAll("^(ADI|ACI|SUI|SBI|ANI|XRI|ORI|CPI) .+$", "$1 N");

        s = s.replaceAll("^IN .+$", "IN N");
        s = s.replaceAll("^OUT .+$", "OUT N");

        return s;
    }

    private void markModified() {
        if (!modified) {
            setModified(true);
        }

        updateStatus();
    }

    private void setModified(boolean modified) {
        this.modified = modified;
        updateTitle();
    }

    private void updateTitle() {
        String fileName;

        if (currentFile == null) {
            fileName = "Untitled";
        } else {
            fileName = currentFile.getFileName().toString();
        }

        String dirtyMarker = modified ? "*" : "";
        setTitle(dirtyMarker + fileName + " - Swing Text Editor");
    }

    private void updateStatus() {
        try {
            int caret = textArea.getCaretPosition();
            Element root = textArea.getDocument().getDefaultRootElement();
            int line = root.getElementIndex(caret);
            int lineStart = root.getElement(line).getStartOffset();
            int column = caret - lineStart;

            statusLabel.setText("Line " + (line + 1) + ", Column " + (column + 1));
        } catch (Exception exception) {
            statusLabel.setText("Line 1, Column 1");
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message,
                "Error",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private static final class LineNumberView extends JComponent
            implements DocumentListener, CaretListener, PropertyChangeListener {

        private static final int LEFT_PADDING = 8;
        private static final int RIGHT_PADDING = 8;
        private static final int MIN_DIGITS = 3;

        private final JTextComponent textComponent;

        private int lastWidth;

        LineNumberView(JTextComponent textComponent) {
            this.textComponent = textComponent;

            setFont(textComponent.getFont());
            setOpaque(true);
            setBackground(new Color(245, 245, 245));
            setForeground(new Color(120, 120, 120));
            setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(210, 210, 210)));

            textComponent.getDocument().addDocumentListener(this);
            textComponent.addCaretListener(this);
            textComponent.addPropertyChangeListener("font", this);

            updatePreferredWidth();
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension textSize = textComponent.getPreferredSize();
            return new Dimension(lastWidth, textSize.height);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();

            try {
                Rectangle clip = g.getClipBounds();

                g.setColor(getBackground());
                g.fillRect(clip.x, clip.y, clip.width, clip.height);

                Font font = textComponent.getFont();
                g.setFont(font);

                FontMetrics fontMetrics = g.getFontMetrics(font);
                Element root = textComponent.getDocument().getDefaultRootElement();

                int startOffset = textComponent.viewToModel2D(new Point(0, clip.y));
                int endOffset = textComponent.viewToModel2D(new Point(0, clip.y + clip.height));

                int startLine = root.getElementIndex(startOffset);
                int endLine = root.getElementIndex(endOffset);
                int currentLine = root.getElementIndex(textComponent.getCaretPosition());

                int lineCount = root.getElementCount();

                if (endLine >= lineCount) {
                    endLine = lineCount - 1;
                }

                for (int line = startLine; line <= endLine; line++) {
                    Element lineElement = root.getElement(line);
                    int lineStartOffset = lineElement.getStartOffset();

                    Rectangle2D lineRectangle;

                    try {
                        lineRectangle = textComponent.modelToView2D(lineStartOffset);
                    } catch (BadLocationException exception) {
                        continue;
                    }

                    if (lineRectangle == null) {
                        continue;
                    }

                    String lineNumber = Integer.toString(line + 1);

                    int x = getWidth()
                            - RIGHT_PADDING
                            - fontMetrics.stringWidth(lineNumber);

                    int y = (int) lineRectangle.getY()
                            + fontMetrics.getAscent();

                    if (line == currentLine) {
                        g.setColor(new Color(40, 40, 40));
                    } else {
                        g.setColor(getForeground());
                    }

                    g.drawString(lineNumber, x, y);
                }

                g.setColor(new Color(210, 210, 210));
                g.drawLine(getWidth() - 1, clip.y, getWidth() - 1, clip.y + clip.height);
            } finally {
                g.dispose();
            }
        }

        private void updatePreferredWidth() {
            FontMetrics fontMetrics = getFontMetrics(textComponent.getFont());
            Element root = textComponent.getDocument().getDefaultRootElement();

            int lineCount = Math.max(1, root.getElementCount());
            int digits = Math.max(MIN_DIGITS, Integer.toString(lineCount).length());

            int width = LEFT_PADDING
                    + RIGHT_PADDING
                    + fontMetrics.charWidth('0') * digits;

            if (width != lastWidth) {
                lastWidth = width;
                revalidate();
            }

            repaint();
        }

        @Override
        public void insertUpdate(DocumentEvent event) {
            updatePreferredWidth();
        }

        @Override
        public void removeUpdate(DocumentEvent event) {
            updatePreferredWidth();
        }

        @Override
        public void changedUpdate(DocumentEvent event) {
            repaint();
        }

        @Override
        public void caretUpdate(CaretEvent event) {
            repaint();
        }

        @Override
        public void propertyChange(PropertyChangeEvent event) {
            if ("font".equals(event.getPropertyName())) {
                setFont(textComponent.getFont());
                updatePreferredWidth();
            }
        }
    }
}