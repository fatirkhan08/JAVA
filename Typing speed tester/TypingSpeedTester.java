import javax.swing.*;
import javax.swing.border.*;
import javax.swing.Timer;
import javax.swing.text.PlainDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import java.awt.*;
import java.awt.event.*;    
import java.util.Random;

public class TypingSpeedTester extends JFrame {

    // ── Color palette ──────────────────────────────────────────────
    private static final Color BG          = new Color(15, 15, 20);
    private static final Color SURFACE     = new Color(24, 24, 32);
    private static final Color ACCENT      = new Color(99, 202, 183);
    private static final Color ACCENT_DIM  = new Color(99, 202, 183, 60);
    private static final Color TEXT_MAIN   = new Color(230, 230, 240);
    private static final Color TEXT_DIM    = new Color(100, 100, 120);
    private static final Color CORRECT     = new Color(99, 202, 183);
    private static final Color WRONG       = new Color(255, 100, 100);
    private static final Color PENDING     = new Color(160, 160, 180);
    private static final Color CURSOR_COL  = new Color(255, 220, 80);

    // ── Sample sentences ───────────────────────────────────────────
    private static final String[] SENTENCES = {
        "The quick brown fox jumps over the lazy dog near the riverbank",
        "Programming is the art of telling another human what one wants the computer to do",
        "Simplicity is the soul of efficiency and the mark of a true expert",
        "A journey of a thousand miles begins with a single keystroke",
        "To write clean code is to show respect for the people who will read it",
        "Every great developer you know got there by solving problems they were unqualified to solve",
        "First make it work then make it right and finally make it fast",
        "The best error message is the one that never shows up in the first place",
        "Code is like humor when you have to explain it it is bad",
        "Measuring programming progress by lines of code is like measuring flight progress by fuel"
    };

    // ── State ───────────────────────────────────────────────────────
    private String targetText = "";
    private StringBuilder typed = new StringBuilder();
    private long startTime = 0;
    private boolean started = false;
    private boolean finished = false;
    private Timer liveTimer;

    // ── UI components ───────────────────────────────────────────────
    private TextDisplayPanel displayPanel;
    private JTextField inputField;
    private JLabel wpmLabel, accuracyLabel, timeLabel, statusLabel;
    private JButton restartButton;
    private JPanel statsPanel;

    // ═══════════════════════════════════════════════════════════════
    public TypingSpeedTester() {
        super("Typing Speed Tester");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(820, 540);
        setLocationRelativeTo(null);
        setResizable(false);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(0, 0));

        buildUI();
        loadNewSentence();

        liveTimer = new Timer(200, e -> refreshStats());
        setVisible(true);
    }

    // ── UI construction ─────────────────────────────────────────────
    private void buildUI() {
        // ── Header ──
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(BG);
        header.setBorder(new EmptyBorder(28, 40, 10, 40));

        JLabel title = new JLabel("TYPE RACER");
        title.setFont(loadFont("Monospaced", Font.BOLD, 13));
        title.setForeground(ACCENT);
        title.setBackground(BG);

        statusLabel = new JLabel("Start typing to begin…");
        statusLabel.setFont(loadFont("Monospaced", Font.PLAIN, 11));
        statusLabel.setForeground(TEXT_DIM);

        header.add(title, BorderLayout.WEST);
        header.add(statusLabel, BorderLayout.EAST);

        // ── Text display ──
        displayPanel = new TextDisplayPanel();
        displayPanel.setPreferredSize(new Dimension(740, 130));

        JPanel displayWrapper = new JPanel(new BorderLayout());
        displayWrapper.setBackground(BG);
        displayWrapper.setBorder(new EmptyBorder(10, 40, 10, 40));
        displayWrapper.add(displayPanel, BorderLayout.CENTER);

        // ── Input field ──
        inputField = new JTextField();
        inputField.setBackground(SURFACE);
        inputField.setForeground(TEXT_MAIN);
        inputField.setCaretColor(CURSOR_COL);
        inputField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        inputField.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(ACCENT_DIM, 1, true),
            new EmptyBorder(10, 14, 10, 14)
        ));
        inputField.setDisabledTextColor(TEXT_DIM);

        inputField.addKeyListener(new KeyAdapter() {
            @Override public void keyTyped(KeyEvent e) {
                if (finished) return;
                char c = e.getKeyChar();
                if (c == KeyEvent.VK_BACK_SPACE) {
                    if (typed.length() > 0) typed.deleteCharAt(typed.length() - 1);
                    e.consume();
                } else if (c >= 32 && c < 127) {
                    if (!started) beginTest();
                    if (typed.length() < targetText.length()) typed.append(c);
                    e.consume();
                }
                displayPanel.repaint();
                checkFinished();
                refreshStats();
            }
        });

        // Prevent default JTextField editing; we manage the buffer ourselves
        inputField.addKeyListener(new KeyAdapter() {});

        // Override so only our keyTyped logic runs
        inputField.setDocument(new PlainDocument() {
            @Override public void insertString(int offs, String str, AttributeSet a)
                    throws BadLocationException {
                // intentionally block default insertions
            }
            @Override public void remove(int offs, int len)
                    throws BadLocationException {
                // intentionally block default removals
            }
        });

        JPanel inputWrapper = new JPanel(new BorderLayout());
        inputWrapper.setBackground(BG);
        inputWrapper.setBorder(new EmptyBorder(0, 40, 14, 40));
        inputWrapper.add(inputField, BorderLayout.CENTER);

        // ── Stats bar ──
        statsPanel = buildStatsPanel();

        // ── Assemble ──
        JPanel center = new JPanel();
        center.setBackground(BG);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.add(displayWrapper);
        center.add(inputWrapper);

        add(header,      BorderLayout.NORTH);
        add(center,      BorderLayout.CENTER);
        add(statsPanel,  BorderLayout.SOUTH);
    }

    private JPanel buildStatsPanel() {
        JPanel panel = new JPanel(new GridLayout(1, 4, 0, 0));
        panel.setBackground(SURFACE);
        panel.setBorder(new EmptyBorder(18, 40, 18, 40));

        wpmLabel      = statWidget(panel, "WPM",       "0");
        accuracyLabel = statWidget(panel, "ACCURACY",  "—");
        timeLabel     = statWidget(panel, "TIME",      "0.0s");

        // Restart button in 4th slot
        JPanel btnSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnSlot.setBackground(SURFACE);
        restartButton = new JButton("↺  NEW TEST");
        restartButton.setFont(new Font("Monospaced", Font.BOLD, 12));
        restartButton.setForeground(ACCENT);
        restartButton.setBackground(SURFACE);
        restartButton.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(ACCENT, 1, true),
            new EmptyBorder(8, 18, 8, 18)
        ));
        restartButton.setFocusPainted(false);
        restartButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        restartButton.addActionListener(e -> restart());
        restartButton.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e)  { restartButton.setBackground(ACCENT_DIM); }
            public void mouseExited(MouseEvent e)   { restartButton.setBackground(SURFACE);    }
        });
        btnSlot.add(restartButton);
        panel.add(btnSlot);

        return panel;
    }

    /** Creates a labeled stat widget inside parent, returns the value label. */
    private JLabel statWidget(JPanel parent, String title, String initial) {
        JPanel slot = new JPanel();
        slot.setBackground(SURFACE);
        slot.setLayout(new BoxLayout(slot, BoxLayout.Y_AXIS));

        JLabel lbl = new JLabel(title);
        lbl.setFont(new Font("Monospaced", Font.PLAIN, 10));
        lbl.setForeground(TEXT_DIM);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel val = new JLabel(initial);
        val.setFont(new Font("Monospaced", Font.BOLD, 26));
        val.setForeground(TEXT_MAIN);
        val.setAlignmentX(Component.LEFT_ALIGNMENT);

        slot.add(lbl);
        slot.add(val);
        parent.add(slot);
        return val;
    }

    // ── Test logic ──────────────────────────────────────────────────
    private void loadNewSentence() {
        targetText = SENTENCES[new Random().nextInt(SENTENCES.length)];
        typed = new StringBuilder();
        started = false;
        finished = false;
        statusLabel.setText("Start typing to begin…");
        wpmLabel.setText("0");
        accuracyLabel.setText("—");
        timeLabel.setText("0.0s");
        wpmLabel.setForeground(TEXT_MAIN);
        inputField.setEnabled(true);
        inputField.requestFocusInWindow();
        displayPanel.repaint();
    }

    private void beginTest() {
        started = true;
        startTime = System.currentTimeMillis();
        liveTimer.start();
        statusLabel.setText("Go! Go! Go!");
    }

    private void checkFinished() {
        if (typed.length() == targetText.length()) {
            finished = true;
            liveTimer.stop();
            statusLabel.setText("✓  Finished! Press ↺ for a new test.");
            wpmLabel.setForeground(ACCENT);
            refreshStats();
        }
    }

    private void refreshStats() {
        if (!started) return;

        double elapsedMin = (System.currentTimeMillis() - startTime) / 60000.0;
        double elapsedSec = elapsedMin * 60.0;

        // WPM = (chars typed / 5) / minutes
        int words = (int) (typed.length() / 5.0 / Math.max(elapsedMin, 0.001));
        timeLabel.setText(String.format("%.1fs", elapsedSec));
        wpmLabel.setText(String.valueOf(words));

        // Accuracy
        if (typed.length() > 0) {
            int correct = 0;
            for (int i = 0; i < typed.length(); i++) {
                if (typed.charAt(i) == targetText.charAt(i)) correct++;
            }
            int pct = (int) (correct * 100.0 / typed.length());
            accuracyLabel.setText(pct + "%");
            accuracyLabel.setForeground(pct >= 90 ? CORRECT : pct >= 70 ? Color.ORANGE : WRONG);
        }
    }

    private void restart() {
        liveTimer.stop();
        loadNewSentence();
    }

    // ── Custom text display panel ────────────────────────────────────
    class TextDisplayPanel extends JPanel {
        TextDisplayPanel() {
            setBackground(SURFACE);
            setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(ACCENT_DIM, 1, true),
                new EmptyBorder(20, 24, 20, 24)
            ));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Font font = new Font("Monospaced", Font.PLAIN, 18);
            g2.setFont(font);
            FontMetrics fm = g2.getFontMetrics(font);

            int x = 0, y = fm.getAscent() + 4;
            int maxW = getWidth() - 48;
            int lineH = fm.getHeight() + 4;

            for (int i = 0; i < targetText.length(); i++) {
                char ch = targetText.charAt(i);
                String s = String.valueOf(ch);
                int cw = fm.charWidth(ch);

                // Wrap
                if (x + cw > maxW) { x = 0; y += lineH; }

                // Cursor
                if (i == typed.length() && started && !finished) {
                    g2.setColor(CURSOR_COL);
                    g2.fillRect(x, y - fm.getAscent(), 2, fm.getHeight());
                }

                // Character color
                if (i < typed.length()) {
                    g2.setColor(typed.charAt(i) == ch ? CORRECT : WRONG);
                    if (typed.charAt(i) != ch) {
                        // Underline wrong chars
                        g2.fillRect(x, y + 2, cw, 2);
                    }
                } else {
                    g2.setColor(i == typed.length() ? TEXT_MAIN : PENDING);
                }

                g2.drawString(s, x, y);
                x += cw;
            }

            // Cursor at very end
            if (typed.length() == targetText.length() && !finished) {
                g2.setColor(CURSOR_COL);
                g2.fillRect(x, y - fm.getAscent(), 2, fm.getHeight());
            }
        }
    }

    private Font loadFont(String name, int style, int size) {
        return new Font(name, style, size);
    }

    // ── Entry point ──────────────────────────────────────────────────
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}

        SwingUtilities.invokeLater(TypingSpeedTester::new);
    }
}