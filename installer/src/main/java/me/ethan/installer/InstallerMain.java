package me.ethan.installer;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileSystemView;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/**
 * SCE Client Installer — single file, self-contained.
 *
 * The client JAR is embedded inside this installer as a resource.
 * Build with:  gradlew buildInstaller
 * Run with:   java -jar SCEClient-Installer.jar
 */
public class InstallerMain extends JFrame {

    // ── Palette ──────────────────────────────────────────────────────────────
    static final Color BG          = new Color(0x0D, 0x11, 0x17);
    static final Color CARD        = new Color(0x16, 0x1B, 0x22);
    static final Color BORDER_COL  = new Color(0x30, 0x36, 0x3D);
    static final Color ACCENT      = new Color(0x58, 0xA6, 0xFF);
    static final Color ACCENT_HOV  = new Color(0x79, 0xC0, 0xFF);
    static final Color TEXT        = new Color(0xE6, 0xED, 0xF3);
    static final Color TEXT_DIM    = new Color(0x8B, 0x94, 0x9E);
    static final Color GREEN       = new Color(0x3F, 0xB9, 0x50);
    static final Color RED_COL     = new Color(0xF8, 0x51, 0x49);

    static final String VERSION_ID = "SCEClient-1.8.8";
    static final String CLIENT_LIB_VERSION = "1.8.8";

    // ── State ─────────────────────────────────────────────────────────────────
    private JTextField pathField;
    private JButton    installBtn;
    private JProgressBar progress;
    private JLabel     statusLabel;
    private BufferedImage logo;

    // drag support
    private int dragX, dragY;

    // ── Entry Point ───────────────────────────────────────────────────────────
    public static void main(String[] args) {
        // Force metal L&F so we control all painting
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> new InstallerMain().setVisible(true));
    }

    // ── Constructor ───────────────────────────────────────────────────────────
    public InstallerMain() {
        setUndecorated(true);
        setSize(480, 580);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setBackground(BG);

        // Load embedded logo
        try (InputStream is = getClass().getResourceAsStream("/logo.png")) {
            if (is != null) logo = ImageIO.read(is);
        } catch (Exception ignored) {}

        buildUI();
        addDragSupport();
    }

    // ── UI Construction ───────────────────────────────────────────────────────
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout(0, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(BG);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
            }
        };
        root.setOpaque(false);
        root.setBorder(BorderFactory.createLineBorder(BORDER_COL, 1));

        root.add(buildTitleBar(), BorderLayout.NORTH);
        root.add(buildBody(),     BorderLayout.CENTER);

        setContentPane(root);
        getRootPane().setBorder(new EmptyBorder(0, 0, 0, 0));
    }

    // ── Title Bar ─────────────────────────────────────────────────────────────
    private JPanel buildTitleBar() {
        JPanel bar = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(CARD);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(BORDER_COL);
                g2.drawLine(0, getHeight()-1, getWidth(), getHeight()-1);
                g2.dispose();
            }
        };
        bar.setOpaque(false);
        bar.setPreferredSize(new Dimension(480, 36));
        bar.setBorder(new EmptyBorder(0, 14, 0, 8));

        JLabel title = new JLabel("SCE Client Installer");
        title.setForeground(TEXT);
        title.setFont(new Font("SansSerif", Font.BOLD, 13));
        bar.add(title, BorderLayout.WEST);

        // Close button
        JButton close = new RoundButton("✕", RED_COL);
        close.setPreferredSize(new Dimension(24, 24));
        close.addActionListener(e -> System.exit(0));

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 6));
        btnPanel.setOpaque(false);
        btnPanel.add(close);
        bar.add(btnPanel, BorderLayout.EAST);

        return bar;
    }

    // ── Body ──────────────────────────────────────────────────────────────────
    private JPanel buildBody() {
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(20, 28, 28, 28));

        // Logo
        body.add(buildLogoPanel());
        body.add(Box.createVerticalStrut(8));

        // Titles
        JLabel name = centered(new JLabel("SCE Client"));
        name.setFont(new Font("SansSerif", Font.BOLD, 26));
        name.setForeground(TEXT);
        body.add(name);

        JLabel sub = centered(new JLabel("v1.8.8 (stable profile)  ·  Minecraft 1.8.9"));
        sub.setFont(new Font("SansSerif", Font.PLAIN, 13));
        sub.setForeground(TEXT_DIM);
        body.add(sub);
        body.add(Box.createVerticalStrut(24));

        // Divider
        body.add(divider());
        body.add(Box.createVerticalStrut(18));

        // Install location
        body.add(buildPathRow());
        body.add(Box.createVerticalStrut(6));

        JLabel hint = centered(new JLabel("Requires Minecraft 1.8.9 vanilla to be launched once first."));
        hint.setFont(new Font("SansSerif", Font.PLAIN, 11));
        hint.setForeground(TEXT_DIM);
        body.add(hint);
        body.add(Box.createVerticalStrut(22));

        // Progress
        progress = new JProgressBar(0, 100);
        progress.setValue(0);
        progress.setStringPainted(false);
        progress.setForeground(ACCENT);
        progress.setBackground(CARD);
        progress.setBorderPainted(false);
        progress.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
        progress.setPreferredSize(new Dimension(Integer.MAX_VALUE, 6));
        progress.setAlignmentX(0.5f);
        progress.setUI(new javax.swing.plaf.basic.BasicProgressBarUI() {
            @Override protected void paintDeterminate(Graphics g, JComponent c) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // track
                g2.setColor(BORDER_COL);
                g2.fillRoundRect(0, 0, c.getWidth(), c.getHeight(), 6, 6);
                // fill
                int filled = (int) (c.getWidth() * (double) progressBar.getValue() / progressBar.getMaximum());
                if (filled > 0) {
                    GradientPaint gp = new GradientPaint(0, 0, ACCENT, filled, 0, ACCENT_HOV);
                    g2.setPaint(gp);
                    g2.fillRoundRect(0, 0, filled, c.getHeight(), 6, 6);
                }
                g2.dispose();
            }
        });
        body.add(progress);
        body.add(Box.createVerticalStrut(8));

        statusLabel = centered(new JLabel("Ready to install."));
        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        statusLabel.setForeground(TEXT_DIM);
        body.add(statusLabel);
        body.add(Box.createVerticalStrut(20));

        // Install button
        installBtn = new BigButton("INSTALL");
        installBtn.setAlignmentX(0.5f);
        installBtn.addActionListener(e -> startInstall());
        body.add(installBtn);

        return body;
    }

    // ── Logo panel ────────────────────────────────────────────────────────────
    private JPanel buildLogoPanel() {
        JPanel panel = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (logo == null) return;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                int s = 96;
                int x = (getWidth() - s) / 2;
                int y = (getHeight() - s) / 2;

                // Glow effect
                for (int i = 18; i > 0; i -= 3) {
                    float alpha = 0.03f + (18 - i) * 0.005f;
                    g2.setColor(new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), (int)(alpha * 255)));
                    g2.fillOval(x - i, y - i, s + i*2, s + i*2);
                }

                // Clip to circle, draw logo
                Shape clip = new Ellipse2D.Float(x, y, s, s);
                g2.setClip(clip);
                g2.drawImage(logo, x, y, s, s, null);
                g2.setClip(null);

                // Circle border
                g2.setColor(ACCENT);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(x, y, s, s);

                g2.dispose();
            }
        };
        panel.setOpaque(false);
        panel.setPreferredSize(new Dimension(480, 116));
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 116));
        return panel;
    }

    // ── Path row ──────────────────────────────────────────────────────────────
    private JPanel buildPathRow() {
        JLabel lbl = new JLabel("Install Location:");
        lbl.setForeground(TEXT_DIM);
        lbl.setFont(new Font("SansSerif", Font.PLAIN, 12));

        pathField = new JTextField(detectMinecraftPath()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                g2.setColor(BORDER_COL);
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 6, 6);
                g2.dispose();
                setOpaque(false);
                super.paintComponent(g);
            }
        };
        pathField.setForeground(TEXT);
        pathField.setCaretColor(ACCENT);
        pathField.setFont(new Font("SansSerif", Font.PLAIN, 12));
        pathField.setBorder(new EmptyBorder(5, 10, 5, 10));
        pathField.setOpaque(false);

        JButton browse = new SmallButton("Browse");
        browse.addActionListener(e -> browseForPath());

        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        row.add(lbl,       BorderLayout.NORTH);
        JPanel input = new JPanel(new BorderLayout(6, 0));
        input.setOpaque(false);
        input.setBorder(new EmptyBorder(4, 0, 0, 0));
        input.add(pathField, BorderLayout.CENTER);
        input.add(browse,    BorderLayout.EAST);
        row.add(input, BorderLayout.CENTER);
        return row;
    }

    // ── Install Logic ─────────────────────────────────────────────────────────
    private void startInstall() {
        File mcDir = new File(pathField.getText().trim());
        if (!mcDir.exists()) {
            setStatus("✗ Directory not found: " + mcDir.getPath(), RED_COL);
            return;
        }

        // Check embedded client exists before starting
        if (InstallerMain.class.getResourceAsStream("/client.jar") == null) {
            setStatus("✗ Embedded client not found — rebuild with: gradlew buildInstaller", RED_COL);
            return;
        }

        installBtn.setEnabled(false);
        progress.setValue(0);
        setStatus("Starting installation…", TEXT_DIM);

        new Thread(() -> {
            try {
                File versionDir = new File(mcDir, "versions/" + VERSION_ID);
                setProgress(10, "Creating version folder…");
                versionDir.mkdirs();

                setProgress(30, "Installing client library…");
                // Install the fat client jar as a LOCAL library so the launcher
                // puts it on the classpath BEFORE vanilla 1.8.9 classes.
                // The launcher will never try to download it (no url/sha1) and
                // will not overwrite it because "downloads" is absent.
                File clientLibDir = new File(mcDir, "libraries/me/ethan/sceclient/sceclient-client/" + CLIENT_LIB_VERSION);
                clientLibDir.mkdirs();
                try (InputStream clientStream = InstallerMain.class.getResourceAsStream("/client.jar")) {
                    Files.copy(clientStream,
                               new File(clientLibDir, "sceclient-client-" + CLIENT_LIB_VERSION + ".jar").toPath(),
                               StandardCopyOption.REPLACE_EXISTING);
                }

                setProgress(50, "Installing tweaker library…");
                File tweakerDir = new File(mcDir, "libraries/me/ethan/sceclient/sceclient-tweaker/1.0");
                tweakerDir.mkdirs();
                InputStream tweakerStream = InstallerMain.class.getResourceAsStream("/sceclient-tweaker.jar");
                if (tweakerStream != null) {
                    try {
                        Files.copy(tweakerStream,
                                   new File(tweakerDir, "sceclient-tweaker-1.0.jar").toPath(),
                                   StandardCopyOption.REPLACE_EXISTING);
                    } finally {
                        tweakerStream.close();
                    }
                }

                setProgress(70, "Writing version JSON…");
                writeVersionJson(new File(versionDir, VERSION_ID + ".json"));

                setProgress(100, null);
                SwingUtilities.invokeLater(() -> showSuccess(mcDir));

            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    setStatus("✗ " + ex.getMessage(), RED_COL);
                    installBtn.setEnabled(true);
                });
            }
        }, "sce-installer").start();
    }

    private void setProgress(int pct, String msg) {
        SwingUtilities.invokeLater(() -> {
            progress.setValue(pct);
            if (msg != null) setStatus(msg, TEXT_DIM);
        });
        try { Thread.sleep(250); } catch (InterruptedException ignored) {}
    }

    private void writeVersionJson(File out) throws IOException {
        // Version JSON strategy (matches MelonClient working pattern on TLauncher):
        // - "inheritsFrom": "1.8.9" → launcher inherits all vanilla libs and jar from 1.8.9.
        //   TLauncher will NOT overwrite versions/SCEClient-1.8.9/SCEClient-1.8.9.jar
        //   because we do NOT create that file — instead the client is a library.
        // - Client fat jar is a LOCAL library (no url → launcher never downloads it).
        //   Launcher adds it to classpath if the file exists locally.
        // - assets: "1.8" → must match the actual hash-based asset index MC 1.8.9 uses.
        //   Using "legacy" here causes Minecraft to look for flat-file sounds that don't
        //   exist in the 1.8 assets folder structure, resulting in complete silence.

        String json = "{\n"
            + "  \"id\": \"" + VERSION_ID + "\",\n"
            + "  \"inheritsFrom\": \"1.8.9\",\n"
            + "  \"type\": \"release\",\n"
            + "  \"mainClass\": \"net.minecraft.launchwrapper.Launch\",\n"
            + "  \"assets\": \"1.8\",\n"
            + "  \"releaseTime\": \"2024-01-01T00:00:00+00:00\",\n"
            + "  \"time\": \"2024-01-01T00:00:00+00:00\",\n"
            + "  \"minimumLauncherVersion\": 0,\n"
            + "  \"minecraftArguments\": \"--username ${auth_player_name} --version ${version_name}"
            +    " --gameDir ${game_directory} --assetsDir ${assets_root}"
            +    " --assetIndex ${assets_index_name} --uuid ${auth_uuid}"
            +    " --accessToken ${auth_access_token} --userProperties ${user_properties}"
            +    " --userType ${user_type}"
            +    " --tweakClass me.ethan.sceclient.launch.sceclientTweaker\",\n"
            + "  \"libraries\": [\n"
            + "    {\n"
            + "      \"name\": \"net.minecraft:launchwrapper:1.12\",\n"
            + "      \"url\": \"https://libraries.minecraft.net/\"\n"
            + "    },\n"
            + "    {\n"
            + "      \"name\": \"me.ethan.sceclient:sceclient-tweaker:1.0\"\n"
            + "    },\n"
            + "    {\n"
            + "      \"name\": \"me.ethan.sceclient:sceclient-client:" + CLIENT_LIB_VERSION + "\"\n"
            + "    }\n"
            + "  ]\n"
            + "}\n";
        Files.write(out.toPath(), json.getBytes(StandardCharsets.UTF_8));
    }

    private void showSuccess(File mcDir) {
        setStatus("✓ Installation complete!", GREEN);
        installBtn.setText("DONE  ✓");
        installBtn.setEnabled(true);

        JOptionPane.showMessageDialog(this,
            "<html><body style='width:300px;font-family:SansSerif'>"
            + "<b style='font-size:14px'>Installation Complete!</b><br><br>"
            + "Open the <b>Minecraft Launcher</b>, select version<br>"
            + "<b>" + VERSION_ID + "</b> and press Play.<br><br>"
            + "<small style='color:#8B949E'>Note: Make sure you have launched<br>"
            + "vanilla Minecraft 1.8.9 at least once first.</small>"
            + "</body></html>",
            "SCE Client Installed", JOptionPane.INFORMATION_MESSAGE);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private void setStatus(String msg, Color color) {
        statusLabel.setText(msg);
        statusLabel.setForeground(color);
    }

    private void browseForPath() {
        JFileChooser chooser = new JFileChooser(pathField.getText().trim());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select .minecraft folder");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            pathField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private static String detectMinecraftPath() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            String appdata = System.getenv("APPDATA");
            if (appdata != null) return appdata + "\\.minecraft";
        } else if (os.contains("mac")) {
            return System.getProperty("user.home") + "/Library/Application Support/minecraft";
        }
        return System.getProperty("user.home") + "/.minecraft";
    }

    // ── Drag support ──────────────────────────────────────────────────────────
    private void addDragSupport() {
        MouseAdapter drag = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { dragX = e.getX(); dragY = e.getY(); }
            @Override public void mouseDragged(MouseEvent e)  {
                setLocation(getX() + e.getX() - dragX, getY() + e.getY() - dragY);
            }
        };
        addMouseListener(drag);
        addMouseMotionListener(drag);
    }

    // ── Utility ───────────────────────────────────────────────────────────────
    private static JLabel centered(JLabel l) {
        l.setAlignmentX(0.5f);
        return l;
    }

    private static JPanel divider() {
        JPanel d = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(BORDER_COL);
                g.drawLine(0, getHeight()/2, getWidth(), getHeight()/2);
            }
        };
        d.setOpaque(false);
        d.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        d.setPreferredSize(new Dimension(Integer.MAX_VALUE, 1));
        return d;
    }

    // ── Custom Button Classes ─────────────────────────────────────────────────

    /** Large install button */
    static class BigButton extends JButton {
        private boolean hovered;
        BigButton(String text) {
            super(text);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setForeground(Color.WHITE);
            setFont(new Font("SansSerif", Font.BOLD, 15));
            setPreferredSize(new Dimension(380, 44));
            setMaximumSize(new Dimension(380, 44));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true;  repaint(); }
                @Override public void mouseExited (MouseEvent e) { hovered = false; repaint(); }
            });
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg = isEnabled() ? (hovered ? ACCENT_HOV : ACCENT) : BORDER_COL;
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.setColor(Color.WHITE);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int tx = (getWidth()  - fm.stringWidth(getText())) / 2;
            int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(getText(), tx, ty);
            g2.dispose();
        }
    }

    /** Small secondary button (Browse) */
    static class SmallButton extends JButton {
        private boolean hovered;
        SmallButton(String text) {
            super(text);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setForeground(ACCENT);
            setFont(new Font("SansSerif", Font.PLAIN, 12));
            setPreferredSize(new Dimension(80, 30));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true;  repaint(); }
                @Override public void mouseExited (MouseEvent e) { hovered = false; repaint(); }
            });
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(hovered ? BORDER_COL : CARD);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
            g2.setColor(BORDER_COL);
            g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 6, 6);
            FontMetrics fm = g2.getFontMetrics(getFont());
            int tx = (getWidth()  - fm.stringWidth(getText())) / 2;
            int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
            g2.setFont(getFont());
            g2.setColor(ACCENT);
            g2.drawString(getText(), tx, ty);
            g2.dispose();
        }
    }

    /** Small round close / action button */
    static class RoundButton extends JButton {
        private final Color accent;
        private boolean hovered;
        RoundButton(String text, Color accent) {
            super(text);
            this.accent = accent;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setForeground(TEXT_DIM);
            setFont(new Font("SansSerif", Font.BOLD, 11));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true;  repaint(); }
                @Override public void mouseExited (MouseEvent e) { hovered = false; repaint(); }
            });
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (hovered) {
                g2.setColor(accent);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.setColor(Color.WHITE);
            } else {
                g2.setColor(BORDER_COL);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.setColor(TEXT_DIM);
            }
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int tx = (getWidth()  - fm.stringWidth(getText())) / 2;
            int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(getText(), tx, ty);
            g2.dispose();
        }
    }
}
