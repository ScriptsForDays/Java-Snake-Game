package snake;

import javax.swing.JPanel;
import java.awt.event.*;
import java.awt.*;
import javax.swing.*;
import java.util.Random;
import java.util.ArrayDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.io.BufferedInputStream;
import java.io.InputStream;
import javax.sound.sampled.*;

public class GamePanel extends JPanel implements ActionListener {
    static final int PIXEL_SIZE = 20;
    static final int SCREEN_WIDTH = 700;
    static final int SCREEN_HEIGHT = 700;
    static final int ALL_PIXELS = (SCREEN_WIDTH * SCREEN_HEIGHT) / PIXEL_SIZE;
    static final Color BACKGROUND = new Color(18, 18, 18);
    static final Color GRID_COLOR = new Color(56, 56, 56);
    static final Color PANEL_TEXT = new Color(230, 230, 230);
    static final Color BUTTON_BG = new Color(40, 40, 40);
    static final Color BUTTON_BORDER = new Color(110, 110, 110);
    static final Color SNAKE_HEAD = new Color(120, 220, 120);
    static final Color SNAKE_BODY = new Color(80, 180, 80);
    static final Color APPLE_RED = new Color(220, 70, 70);
    static final Color OVERLAY_BG = new Color(30, 30, 30);
    static final Color DESTRUCTIVE_TEXT = new Color(255, 130, 130);
    static final Color MUTED_TEXT = new Color(160, 160, 160);
    static final Color SUCCESS_TEXT = new Color(140, 200, 140);
    static final String DELETE_HINT_DEFAULT = "Deletes all saved high scores\nacross every difficulty";

    private record SnakeSkin(Color head, Color body, Color eyes) {}

    private static Color darken(Color color, int amount) {
        return new Color(
                Math.max(0, color.getRed() - amount),
                Math.max(0, color.getGreen() - amount),
                Math.max(0, color.getBlue() - amount));
    }

    private static SnakeSkin skin(Color head, Color body) {
        return new SnakeSkin(head, body, darken(head, 80));
    }

    private static final SnakeSkin[] SKINS = {
            skin(new Color(120, 220, 120), new Color(80, 180, 80)),
            skin(new Color(100, 180, 255), new Color(60, 140, 220)),
            skin(new Color(180, 120, 255), new Color(140, 80, 220)),
            skin(new Color(255, 100, 100), new Color(220, 60, 60)),
            skin(new Color(255, 215, 80), new Color(220, 180, 40)),
            skin(new Color(80, 220, 200), new Color(40, 180, 160)),
            skin(new Color(255, 150, 200), new Color(220, 100, 170)),
            skin(new Color(255, 160, 80), new Color(220, 120, 40)),
            skin(new Color(180, 255, 80), new Color(140, 220, 40)),
            skin(new Color(80, 240, 255), new Color(40, 200, 220)),
            skin(new Color(200, 200, 220), new Color(160, 160, 190)),
            skin(new Color(255, 120, 180), new Color(220, 80, 150)),
            skin(new Color(140, 255, 140), new Color(100, 220, 100)),
            skin(new Color(255, 200, 100), new Color(220, 160, 60)),
            skin(new Color(160, 140, 255), new Color(120, 100, 220)),
            skin(new Color(255, 80, 160), new Color(220, 40, 130)),
            skin(new Color(120, 200, 255), new Color(80, 160, 220)),
            skin(new Color(220, 180, 120), new Color(190, 140, 80)),
            skin(new Color(180, 255, 180), new Color(140, 220, 140)),
            skin(new Color(255, 140, 120), new Color(220, 100, 80)),
            skin(new Color(100, 255, 200), new Color(60, 220, 160)),
            skin(new Color(200, 120, 255), new Color(160, 80, 220)),
            skin(new Color(255, 220, 100), new Color(220, 180, 60)),
            skin(new Color(120, 160, 255), new Color(80, 120, 220)),
            skin(new Color(255, 100, 140), new Color(220, 60, 100)),
            skin(new Color(160, 255, 220), new Color(120, 220, 180)),
            skin(new Color(220, 140, 255), new Color(180, 100, 220)),
            skin(new Color(255, 180, 80), new Color(220, 140, 40)),
            skin(new Color(100, 220, 140), new Color(60, 180, 100)),
            skin(new Color(180, 180, 255), new Color(140, 140, 220))
    };

    int selectedSkinIndex = 0;
    Color snakeHeadColor;
    Color snakeBodyColor;
    Color snakeEyeColor;
    static int DELAY = 100;
    static final int FRAME_DELAY = 16;

    final int x[] = new int[ALL_PIXELS];
    final int y[] = new int[ALL_PIXELS];
    final int prevX[] = new int[ALL_PIXELS];
    final int prevY[] = new int[ALL_PIXELS];

    int size = 6;
    int points;
    int appleXLoc;
    int appleYLoc;

    enum Direction { UP, DOWN, LEFT, RIGHT, NONE }

    boolean right = true;
    boolean left = false;
    boolean up = false;
    boolean down = false;
    Direction currentDirection = Direction.RIGHT;
    final ArrayDeque<Direction> directionQueue = new ArrayDeque<>(2);
    static final int MAX_QUEUED_TURNS = 2;

    long lastTickTime;
    long tickNanos;

    boolean gameOn = false;
    int gameState = 0; // 0 = start screen, 1 = playing, 2 = game over
    Timer timer;
    Random random;
    JLabel title;
    JPanel difficultyPanel;
    JButton easy, medium, hard, restart;
    JButton skinsButton, optionsButton;
    JPanel skinsOverlay, optionsOverlay;
    JPanel confirmOverlay;
    JLabel confirmTitleLabel;
    JLabel confirmMessageLabel;
    JLabel deleteHintLabel;
    JButton confirmPrimaryButton;
    JButton confirmSecondaryButton;
    Runnable confirmPrimaryAction;
    Runnable confirmSecondaryAction;
    JButton[] skinSwatches;
    JCheckBox alwaysOnTopCheckBox;
    JCheckBox muteSoundCheckBox;
    boolean soundMuted;
    boolean skinsPanelOpen;
    boolean optionsPanelOpen;
    Clip eatSound;
    Clip deathSound;
    Clip[] turnSounds;
    int turnSoundIndex = 0;
    private final ExecutorService audioExecutor = Executors.newSingleThreadExecutor(r -> new Thread(r, "SoundPlayer"));
    private final ScoreStorage scoreStorage = new ScoreStorage();
    ScoreStorage.Difficulty currentDifficulty = ScoreStorage.Difficulty.MEDIUM;

    TitleScreenHandler EB = new TitleScreenHandler();
    TitleScreenHandler MB = new TitleScreenHandler();
    TitleScreenHandler HB = new TitleScreenHandler();
    RestartHandler RB = new RestartHandler();

    GamePanel() {
        random = new Random();
        loadSounds();
        this.setPreferredSize(new Dimension(SCREEN_WIDTH, SCREEN_HEIGHT));
        this.setBackground(BACKGROUND);
        this.setFocusable(true);
        this.setFocusTraversalKeysEnabled(false);
        this.setDoubleBuffered(true);
        this.setLayout(null);
        setupKeyBindings();
        SwingUtilities.invokeLater(this::requestFocusInWindow);

        title = new JLabel("Google Snake");
        title.setForeground(new Color(140, 250, 140));
        title.setFont(new Font("Arial", Font.BOLD, 58));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        title.setBounds(0, 90, SCREEN_WIDTH, 80);
        this.add(title);

        difficultyPanel = new JPanel(new GridLayout(1, 3, 0, 0));
        difficultyPanel.setOpaque(false);
        difficultyPanel.setBounds(90, 360, 540, 70);
        easy = createPanelButton("EASY", EB);
        medium = createPanelButton("MEDIUM", MB);
        hard = createPanelButton("HARD", HB);
        difficultyPanel.add(easy);
        difficultyPanel.add(medium);
        difficultyPanel.add(hard);
        this.add(difficultyPanel);

        restart = createButton("RESTART", 260, 360, RB);

        applySkin(0);
        skinsButton = createMenuBarButton("SKINS", 12, 12, e -> toggleSkinsPanel());
        optionsButton = createMenuBarButton("OPTIONS", SCREEN_WIDTH - 102, 12, e -> toggleOptionsPanel());
        buildSkinsPanel();
        buildOptionsPanel();
        buildConfirmOverlay();

        showStartScreen();
    }

    private JButton createButton(String text, int x, int y, ActionListener listener) {
        JButton button = new JButton(text);
        button.setBounds(x, y, 180, 70);
        button.setBackground(BUTTON_BG);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setForeground(PANEL_TEXT);
        button.setFont(new Font("Arial", Font.BOLD, 26));
        button.setFocusPainted(false);
        button.setFocusable(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setBorder(BorderFactory.createLineBorder(BUTTON_BORDER, 2));
        button.addActionListener(listener);
        this.add(button);
        return button;
    }

    private JButton createPanelButton(String text, ActionListener listener) {
        JButton button = new JButton(text);
        button.setBackground(BUTTON_BG);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setForeground(PANEL_TEXT);
        button.setFont(new Font("Arial", Font.BOLD, 26));
        button.setFocusPainted(false);
        button.setFocusable(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setBorder(BorderFactory.createLineBorder(BUTTON_BORDER, 2));
        button.addActionListener(listener);
        return button;
    }

    private JButton createMenuBarButton(String text, int x, int y, ActionListener listener) {
        JButton button = new JButton(text);
        button.setBounds(x, y, 90, 36);
        button.setBackground(BUTTON_BG);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setForeground(PANEL_TEXT);
        button.setFont(new Font("Arial", Font.BOLD, 14));
        button.setFocusPainted(false);
        button.setFocusable(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setBorder(BorderFactory.createLineBorder(BUTTON_BORDER, 2));
        button.addActionListener(listener);
        this.add(button);
        return button;
    }

    private JPanel createOverlayPanel(String title, int width, int height) {
        JPanel panel = new JPanel(null);
        panel.setBounds((SCREEN_WIDTH - width) / 2, (SCREEN_HEIGHT - height) / 2, width, height);
        panel.setBackground(OVERLAY_BG);
        panel.setBorder(BorderFactory.createLineBorder(BUTTON_BORDER, 2));
        panel.setOpaque(true);
        panel.setVisible(false);

        JLabel label = new JLabel(title);
        label.setForeground(PANEL_TEXT);
        label.setFont(new Font("Arial", Font.BOLD, 18));
        label.setBounds(16, 10, width - 32, 28);
        panel.add(label);

        JButton closeButton = new JButton("X");
        closeButton.setBounds(width - 40, 8, 28, 28);
        closeButton.setBackground(BUTTON_BG);
        closeButton.setForeground(PANEL_TEXT);
        closeButton.setFont(new Font("Arial", Font.BOLD, 14));
        closeButton.setFocusPainted(false);
        closeButton.setFocusable(false);
        closeButton.setMargin(new Insets(0, 0, 0, 0));
        closeButton.setBorder(BorderFactory.createLineBorder(BUTTON_BORDER, 1));
        closeButton.addActionListener(e -> hideAllOverlays());
        panel.add(closeButton);

        return panel;
    }

    private void buildSkinsPanel() {
        skinsOverlay = createOverlayPanel("Choose a Skin", 420, 320);
        skinSwatches = new JButton[SKINS.length];

        JPanel grid = new JPanel(new GridLayout(5, 6, 6, 6));
        grid.setOpaque(false);
        grid.setBounds(20, 50, 380, 220);

        for (int i = 0; i < SKINS.length; i++) {
            final int index = i;
            JButton swatch = new JButton();
            swatch.setBackground(SKINS[i].head());
            swatch.setOpaque(true);
            swatch.setContentAreaFilled(true);
            swatch.setFocusPainted(false);
            swatch.setFocusable(false);
            swatch.setMargin(new Insets(0, 0, 0, 0));
            swatch.setBorder(BorderFactory.createLineBorder(
                    i == selectedSkinIndex ? Color.WHITE : BUTTON_BORDER,
                    i == selectedSkinIndex ? 3 : 1));
            swatch.addActionListener(e -> {
                applySkin(index);
                hideAllOverlays();
            });
            skinSwatches[i] = swatch;
            grid.add(swatch);
        }

        skinsOverlay.add(grid);
        this.add(skinsOverlay);
    }

    private void buildOptionsPanel() {
        optionsOverlay = createOverlayPanel("Options", 320, 240);

        alwaysOnTopCheckBox = new JCheckBox("Keep window on top");
        alwaysOnTopCheckBox.setBounds(24, 60, 260, 28);
        alwaysOnTopCheckBox.setOpaque(false);
        alwaysOnTopCheckBox.setForeground(PANEL_TEXT);
        alwaysOnTopCheckBox.setBackground(OVERLAY_BG);
        alwaysOnTopCheckBox.setFont(new Font("Arial", Font.PLAIN, 16));
        alwaysOnTopCheckBox.setFocusable(false);
        alwaysOnTopCheckBox.addActionListener(e -> {
            Window window = SwingUtilities.getWindowAncestor(this);
            if (window != null) {
                window.setAlwaysOnTop(alwaysOnTopCheckBox.isSelected());
            }
        });
        optionsOverlay.add(alwaysOnTopCheckBox);

        muteSoundCheckBox = new JCheckBox("Mute sound");
        muteSoundCheckBox.setBounds(24, 92, 260, 28);
        muteSoundCheckBox.setOpaque(false);
        muteSoundCheckBox.setForeground(PANEL_TEXT);
        muteSoundCheckBox.setBackground(OVERLAY_BG);
        muteSoundCheckBox.setFont(new Font("Arial", Font.PLAIN, 16));
        muteSoundCheckBox.setFocusable(false);
        muteSoundCheckBox.addActionListener(e -> {
            soundMuted = muteSoundCheckBox.isSelected();
            if (soundMuted) {
                stopClip(deathSound);
                stopClip(eatSound);
                stopTurnClips();
            }
        });
        optionsOverlay.add(muteSoundCheckBox);

        JSeparator dataSeparator = new JSeparator();
        dataSeparator.setBounds(24, 118, 260, 1);
        dataSeparator.setForeground(BUTTON_BORDER);
        optionsOverlay.add(dataSeparator);

        JButton deleteDataButton = createOverlayButton(
                "Delete high scores", 24, 132, 260, 36, e -> confirmDeleteSavedData(),
                DESTRUCTIVE_TEXT, BUTTON_BG, new Color(140, 70, 70));
        optionsOverlay.add(deleteDataButton);

        deleteHintLabel = new JLabel(optionsHintHtml(DELETE_HINT_DEFAULT, MUTED_TEXT));
        deleteHintLabel.setBounds(24, 172, 260, 34);
        optionsOverlay.add(deleteHintLabel);

        this.add(optionsOverlay);
    }

    private JButton createOverlayButton(String text, int x, int y, int width, int height, ActionListener listener) {
        return createOverlayButton(text, x, y, width, height, listener, PANEL_TEXT, BUTTON_BG, BUTTON_BORDER);
    }

    private JButton createOverlayButton(String text, int x, int y, int width, int height, ActionListener listener,
                                        Color foreground, Color background, Color border) {
        JButton button = new JButton(text);
        button.setBounds(x, y, width, height);
        button.setBackground(background);
        button.setForeground(foreground);
        button.setFont(new Font("Arial", Font.PLAIN, 15));
        button.setFocusPainted(false);
        button.setFocusable(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setBorder(BorderFactory.createLineBorder(border, 2));
        button.addActionListener(listener);
        return button;
    }

    private void buildConfirmOverlay() {
        int width = 400;
        int height = 210;
        confirmOverlay = new JPanel(null);
        confirmOverlay.setBounds((SCREEN_WIDTH - width) / 2, (SCREEN_HEIGHT - height) / 2, width, height);
        confirmOverlay.setBackground(OVERLAY_BG);
        confirmOverlay.setBorder(BorderFactory.createLineBorder(BUTTON_BORDER, 2));
        confirmOverlay.setVisible(false);

        JButton closeButton = new JButton("X");
        closeButton.setBounds(width - 40, 8, 28, 28);
        closeButton.setBackground(BUTTON_BG);
        closeButton.setForeground(PANEL_TEXT);
        closeButton.setFont(new Font("Arial", Font.BOLD, 14));
        closeButton.setFocusPainted(false);
        closeButton.setFocusable(false);
        closeButton.setMargin(new Insets(0, 0, 0, 0));
        closeButton.setBorder(BorderFactory.createLineBorder(BUTTON_BORDER, 1));
        closeButton.addActionListener(e -> hideConfirmOverlay());
        confirmOverlay.add(closeButton);

        confirmTitleLabel = new JLabel();
        confirmTitleLabel.setForeground(PANEL_TEXT);
        confirmTitleLabel.setFont(new Font("Arial", Font.BOLD, 18));
        confirmTitleLabel.setBounds(20, 16, width - 56, 28);
        confirmOverlay.add(confirmTitleLabel);

        confirmMessageLabel = new JLabel();
        confirmMessageLabel.setForeground(new Color(200, 200, 200));
        confirmMessageLabel.setFont(new Font("Arial", Font.PLAIN, 14));
        confirmMessageLabel.setBounds(20, 52, width - 40, 64);
        confirmOverlay.add(confirmMessageLabel);

        JSeparator separator = new JSeparator();
        separator.setBounds(20, 124, width - 40, 1);
        separator.setForeground(BUTTON_BORDER);
        confirmOverlay.add(separator);

        confirmSecondaryButton = createOverlayButton("Cancel", 20, 148, 170, 40, e -> {
            if (confirmSecondaryAction != null) {
                confirmSecondaryAction.run();
            } else {
                hideConfirmOverlay();
            }
        });
        confirmPrimaryButton = createOverlayButton("Continue", 210, 148, 170, 40, e -> {
            if (confirmPrimaryAction != null) {
                confirmPrimaryAction.run();
            }
        });
        confirmOverlay.add(confirmSecondaryButton);
        confirmOverlay.add(confirmPrimaryButton);
        this.add(confirmOverlay);
    }

    private static String confirmMessageHtml(String text) {
        return "<html><body style='width:340px;color:#c8c8c8;font-family:Arial;font-size:14px;line-height:1.45;'>"
                + text.replace("\n", "<br>") + "</body></html>";
    }

    private static String optionsHintHtml(String text, Color color) {
        String colorHex = String.format("#%06x", color.getRGB() & 0xFFFFFF);
        return "<html><body style='width:250px;color:" + colorHex
                + ";font-family:Arial;font-size:12px;line-height:1.35;'>"
                + text.replace("\n", "<br>") + "</body></html>";
    }

    private void resetDeleteHint() {
        deleteHintLabel.setText(optionsHintHtml(DELETE_HINT_DEFAULT, MUTED_TEXT));
    }

    private void showConfirmDialog(String title, String message, String secondaryLabel, String primaryLabel,
                                   Color primaryForeground, Runnable onPrimary, Runnable onSecondary) {
        confirmTitleLabel.setText(title);
        confirmMessageLabel.setText(confirmMessageHtml(message));
        confirmSecondaryButton.setText(secondaryLabel);
        confirmPrimaryButton.setText(primaryLabel);
        confirmPrimaryButton.setForeground(primaryForeground);
        if (primaryForeground.equals(DESTRUCTIVE_TEXT)) {
            confirmPrimaryButton.setBorder(BorderFactory.createLineBorder(new Color(140, 70, 70), 2));
        } else {
            confirmPrimaryButton.setBorder(BorderFactory.createLineBorder(BUTTON_BORDER, 2));
        }
        confirmPrimaryAction = onPrimary;
        confirmSecondaryAction = onSecondary;
        optionsOverlay.setVisible(false);
        confirmOverlay.setVisible(true);
        bringOverlayToFront(confirmOverlay);
        repaint();
    }

    private void hideConfirmOverlay() {
        confirmOverlay.setVisible(false);
        confirmPrimaryAction = null;
        confirmSecondaryAction = null;
        if (optionsPanelOpen) {
            optionsOverlay.setVisible(true);
            bringOverlayToFront(optionsOverlay);
        }
        repaint();
    }

    private void confirmDeleteSavedData() {
        showConfirmDialog(
                "Delete high scores",
                "This will delete all high scores\nfrom all difficulties.",
                "Cancel",
                "Continue",
                PANEL_TEXT,
                this::showDeleteFinalConfirm,
                null);
    }

    private void showDeleteFinalConfirm() {
        showConfirmDialog(
                "Confirm deletion",
                "This action is permanent and cannot be undone.\nAll high score data will be erased.",
                "Go back",
                "Delete forever",
                DESTRUCTIVE_TEXT,
                () -> {
                    scoreStorage.clearAll();
                    deleteHintLabel.setText(optionsHintHtml("High scores deleted.", SUCCESS_TEXT));
                    hideConfirmOverlay();
                },
                this::confirmDeleteSavedData);
    }

    private void applySkin(int index) {
        selectedSkinIndex = index;
        SnakeSkin skin = SKINS[index];
        snakeHeadColor = skin.head();
        snakeBodyColor = skin.body();
        snakeEyeColor = skin.eyes();
        if (skinSwatches != null) {
            for (int i = 0; i < skinSwatches.length; i++) {
                skinSwatches[i].setBorder(BorderFactory.createLineBorder(
                        i == index ? Color.WHITE : BUTTON_BORDER,
                        i == index ? 3 : 1));
            }
        }
    }

    private void setMenuButtonsVisible(boolean visible) {
        skinsButton.setVisible(visible);
        optionsButton.setVisible(visible);
    }

    private void hideAllOverlays() {
        skinsPanelOpen = false;
        optionsPanelOpen = false;
        skinsOverlay.setVisible(false);
        optionsOverlay.setVisible(false);
        confirmOverlay.setVisible(false);
        confirmPrimaryAction = null;
        confirmSecondaryAction = null;
        if (gameState == 0) {
            difficultyPanel.setVisible(true);
        }
        repaint();
    }

    private void bringOverlayToFront(JPanel overlay) {
        int order = 1;
        for (Component component : getComponents()) {
            if (component != overlay) {
                setComponentZOrder(component, order++);
            }
        }
        setComponentZOrder(overlay, 0);
    }

    private void toggleSkinsPanel() {
        if (skinsPanelOpen) {
            hideAllOverlays();
            return;
        }
        optionsPanelOpen = false;
        optionsOverlay.setVisible(false);
        skinsPanelOpen = true;
        difficultyPanel.setVisible(false);
        skinsOverlay.setVisible(true);
        bringOverlayToFront(skinsOverlay);
    }

    private void toggleOptionsPanel() {
        if (optionsPanelOpen) {
            hideAllOverlays();
            return;
        }
        skinsPanelOpen = false;
        skinsOverlay.setVisible(false);
        optionsPanelOpen = true;
        difficultyPanel.setVisible(false);
        resetDeleteHint();
        optionsOverlay.setVisible(true);
        bringOverlayToFront(optionsOverlay);
    }

    private void showStartScreen() {
        gameState = 0;
        gameOn = false;
        title.setText("Snake Game");
        title.setForeground(Color.green);
        title.setVisible(true);
        difficultyPanel.setVisible(true);
        restart.setVisible(false);
        setMenuButtonsVisible(true);
        hideAllOverlays();
        if (timer != null && timer.isRunning()) {
            timer.stop();
        }
        stopClip(deathSound);
        stopClip(eatSound);
        stopTurnClips();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
        repaint();
    }

    private void showGameOverScreen() {
        gameState = 2;
        gameOn = false;
        scoreStorage.recordScore(currentDifficulty, points);
        title.setVisible(false);
        difficultyPanel.setVisible(false);
        restart.setVisible(true);
        setMenuButtonsVisible(false);
        hideAllOverlays();
        repaint();
    }

    public void startGame() {
        resetGame();
        gameState = 1;
        gameOn = true;
        title.setVisible(false);
        difficultyPanel.setVisible(false);
        restart.setVisible(false);
        setMenuButtonsVisible(false);
        hideAllOverlays();
        lastTickTime = System.nanoTime();
        tickNanos = DELAY * 1_000_000L;
        if (timer != null) {
            timer.stop();
        }
        timer = new Timer(FRAME_DELAY, this);
        timer.setCoalesce(false);
        timer.start();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
    }

    private void resetGame() {
        size = 6;
        points = 0;
        currentDirection = Direction.RIGHT;
        directionQueue.clear();
        applyDirection(Direction.RIGHT);
        x[0] = 0;
        y[0] = 0;
        for (int i = 1; i < size; i++) {
            x[i] = x[0] - i * PIXEL_SIZE;
            y[i] = y[0];
        }
        syncPreviousPositions();
        newApple();
    }

    private void syncPreviousPositions() {
        for (int i = 0; i < size; i++) {
            prevX[i] = x[i];
            prevY[i] = y[i];
        }
    }

    private float getRenderInterpolation() {
        if (!gameOn) {
            return 1f;
        }
        long elapsed = System.nanoTime() - lastTickTime;
        return Math.min(1f, (float) elapsed / tickNanos);
    }

    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        draw(g);
    }

    public void draw(Graphics g) {
        if (gameState == 1 && gameOn) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(BACKGROUND);
            g2.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
            g2.setColor(GRID_COLOR);
            for (int i = 0; i <= SCREEN_HEIGHT / PIXEL_SIZE; i++) {
                g2.drawLine(i * PIXEL_SIZE, 0, i * PIXEL_SIZE, SCREEN_HEIGHT);
                g2.drawLine(0, i * PIXEL_SIZE, SCREEN_WIDTH, i * PIXEL_SIZE);
            }

            g2.setColor(APPLE_RED);
            g2.fillOval(appleXLoc + 2, appleYLoc + 2, PIXEL_SIZE - 4, PIXEL_SIZE - 4);
            g2.setColor(new Color(255, 170, 170));
            g2.fillOval(appleXLoc + 8, appleYLoc + 6, 6, 6);

            float t = getRenderInterpolation();
            for (int i = 0; i < size; i++) {
                int drawX = Math.round(prevX[i] + (x[i] - prevX[i]) * t);
                int drawY = Math.round(prevY[i] + (y[i] - prevY[i]) * t);
                if (i == 0) {
                    drawSnakeHead(g2, drawX, drawY);
                } else {
                    g2.setColor(snakeBodyColor);
                    g2.fillRoundRect(drawX, drawY, PIXEL_SIZE, PIXEL_SIZE, 12, 12);
                }
            }

            g2.setColor(PANEL_TEXT);
            g2.setFont(new Font("Arial", Font.BOLD, 24));
            g2.drawString("Score: " + points, 20, 35);
            g2.dispose();
        } else if (gameState == 2) {
            g.setColor(BACKGROUND);
            g.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
            g.setColor(PANEL_TEXT);
            g.setFont(new Font("Arial", Font.BOLD, 48));
            FontMetrics metrics2 = getFontMetrics(g.getFont());
            g.drawString("You Died.", (SCREEN_WIDTH - metrics2.stringWidth("You Died.")) / 2, 200);
            g.setFont(new Font("Arial", Font.PLAIN, 28));
            FontMetrics metrics1 = getFontMetrics(g.getFont());
            String scoreText = "Score: " + points;
            g.drawString(scoreText, (SCREEN_WIDTH - metrics1.stringWidth(scoreText)) / 2, 260);
            int bestScore = scoreStorage.getHighScore(currentDifficulty);
            String bestText = "Best (" + currentDifficulty.label() + "): " + bestScore;
            g.drawString(bestText, (SCREEN_WIDTH - metrics1.stringWidth(bestText)) / 2, 300);
        }
    }

    private void drawSnakeHead(Graphics2D g2, int drawX, int drawY) {
        g2.setColor(snakeHeadColor);
        g2.fillRoundRect(drawX, drawY, PIXEL_SIZE, PIXEL_SIZE, 12, 12);
        g2.setColor(snakeEyeColor);
        int eyeSize = 4;
        int inset = 5;
        if (right) {
            g2.fillOval(drawX + PIXEL_SIZE - inset - eyeSize, drawY + 4, eyeSize, eyeSize);
            g2.fillOval(drawX + PIXEL_SIZE - inset - eyeSize, drawY + PIXEL_SIZE - 8, eyeSize, eyeSize);
        } else if (left) {
            g2.fillOval(drawX + inset, drawY + 4, eyeSize, eyeSize);
            g2.fillOval(drawX + inset, drawY + PIXEL_SIZE - 8, eyeSize, eyeSize);
        } else if (up) {
            g2.fillOval(drawX + 4, drawY + inset, eyeSize, eyeSize);
            g2.fillOval(drawX + PIXEL_SIZE - 8, drawY + inset, eyeSize, eyeSize);
        } else if (down) {
            g2.fillOval(drawX + 4, drawY + PIXEL_SIZE - inset - eyeSize, eyeSize, eyeSize);
            g2.fillOval(drawX + PIXEL_SIZE - 8, drawY + PIXEL_SIZE - inset - eyeSize, eyeSize, eyeSize);
        }
    }

    public void newApple() {
        boolean onSnake;
        do {
            appleXLoc = random.nextInt(SCREEN_WIDTH / PIXEL_SIZE) * PIXEL_SIZE;
            appleYLoc = random.nextInt(SCREEN_HEIGHT / PIXEL_SIZE) * PIXEL_SIZE;
            onSnake = false;
            for (int i = 0; i < size; i++) {
                if (x[i] == appleXLoc && y[i] == appleYLoc) {
                    onSnake = true;
                    break;
                }
            }
        } while (onSnake);
    }

    public void loadSounds() {
        eatSound = loadClip("sounds/eat.wav");
        deathSound = loadClip("sounds/death.wav");
        turnSounds = new Clip[] {
            loadClip("sounds/turn1.wav"),
            loadClip("sounds/turn2.wav"),
            loadClip("sounds/turn3.wav"),
            loadClip("sounds/turn4.wav"),
            loadClip("sounds/turn5.wav")
        };
    }

    private Clip loadClip(String resourcePath) {
        try (InputStream resourceStream = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (resourceStream == null) {
                System.err.println("Sound resource not found: " + resourcePath);
                return null;
            }
            try (BufferedInputStream buffered = new BufferedInputStream(resourceStream)) {
                AudioInputStream audioIn = AudioSystem.getAudioInputStream(buffered);
                Clip clip = AudioSystem.getClip();
                clip.open(audioIn);
                primeClip(clip);
                return clip;
            }
        } catch (UnsupportedAudioFileException e) {
            System.err.println("Unsupported audio format: " + resourcePath + " - " + e.getMessage());
        } catch (LineUnavailableException e) {
            System.err.println("Audio line unavailable: " + resourcePath + " - " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Unable to load sound resource: " + resourcePath + " - " + e.getMessage());
        }
        return null;
    }

    private void primeClip(Clip clip) {
        if (clip == null) {
            return;
        }
        try {
            clip.setFramePosition(0);
            clip.start();
            clip.stop();
            clip.flush();
            clip.setFramePosition(0);
        } catch (Exception ignored) {
        }
    }

    private void playClip(Clip clip) {
        if (clip == null || soundMuted) {
            return;
        }
        audioExecutor.submit(() -> {
            try {
                if (clip.isRunning()) {
                    clip.stop();
                }
                clip.setFramePosition(0);
                clip.start();
            } catch (Exception ignored) {
            }
        });
    }

    private void stopClip(Clip clip) {
        if (clip == null) {
            return;
        }
        if (clip.isRunning()) {
            clip.stop();
        }
    }

    private void stopTurnClips() {
        if (turnSounds == null) {
            return;
        }
        for (Clip clip : turnSounds) {
            stopClip(clip);
        }
    }

    private void playTurnSound() {
        if (turnSounds == null || turnSounds.length == 0) {
            return;
        }
        playClip(turnSounds[turnSoundIndex]);
        turnSoundIndex = (turnSoundIndex + 1) % turnSounds.length;
    }

    private void requestDirection(Direction direction) {
        if (direction == Direction.NONE) {
            return;
        }
        Direction reference = directionQueue.isEmpty() ? currentDirection : directionQueue.peekLast();
        if (direction == reference || isOpposite(direction, reference)) {
            return;
        }
        if (directionQueue.size() >= MAX_QUEUED_TURNS) {
            directionQueue.pollFirst();
        }
        directionQueue.addLast(direction);
    }

    private boolean isOpposite(Direction a, Direction b) {
        return (a == Direction.LEFT && b == Direction.RIGHT)
                || (a == Direction.RIGHT && b == Direction.LEFT)
                || (a == Direction.UP && b == Direction.DOWN)
                || (a == Direction.DOWN && b == Direction.UP);
    }

    private void applyDirection(Direction direction) {
        currentDirection = direction;
        right = direction == Direction.RIGHT;
        left = direction == Direction.LEFT;
        up = direction == Direction.UP;
        down = direction == Direction.DOWN;
    }

    public void move() {
        for (int i = size; i > 0; i--) {
            x[i] = x[i - 1];
            y[i] = y[i - 1];
        }
        if (left) {
            x[0] = x[0] - PIXEL_SIZE;
        }
        if (right) {
            x[0] = x[0] + PIXEL_SIZE;
        }
        if (up) {
            y[0] = y[0] - PIXEL_SIZE;
        }
        if (down) {
            y[0] = y[0] + PIXEL_SIZE;
        }
    }

    public void checkApple() {
        if ((x[0] == appleXLoc) && (y[0] == appleYLoc)) {
            size++;
            prevX[size - 1] = x[size - 1];
            prevY[size - 1] = y[size - 1];
            points++;
            playClip(eatSound);
            newApple();
        }
    }

    public void checkCollisions() {
        for (int i = size; i > 0; i--) {
            if ((x[0] == x[i]) && (y[0] == y[i])) {
                gameOn = false;
            }
        }
        if (x[0] < 0 || x[0] >= SCREEN_WIDTH || y[0] < 0 || y[0] >= SCREEN_HEIGHT) {
            gameOn = false;
        }
        if (!gameOn) {
            playClip(deathSound);
            timer.stop();
            showGameOverScreen();
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (gameOn) {
            long now = System.nanoTime();
            while (now - lastTickTime >= tickNanos) {
                lastTickTime += tickNanos;
                gameTick();
                if (!gameOn) {
                    break;
                }
            }
        }
        repaint();
    }

    private void gameTick() {
        if (!directionQueue.isEmpty()) {
            applyDirection(directionQueue.pollFirst());
            playTurnSound();
        }
        syncPreviousPositions();
        move();
        checkApple();
        checkCollisions();
    }

    public class TitleScreenHandler implements ActionListener {
        public void actionPerformed(ActionEvent e) {
            if (e.getSource() == easy) {
                DELAY = 130;
                currentDifficulty = ScoreStorage.Difficulty.EASY;
                startGame();
            }
            if (e.getSource() == medium) {
                DELAY = 100;
                currentDifficulty = ScoreStorage.Difficulty.MEDIUM;
                startGame();
            }
            if (e.getSource() == hard) {
                DELAY = 65;
                currentDifficulty = ScoreStorage.Difficulty.HARD;
                startGame();
            }
        }
    }

    public class RestartHandler implements ActionListener {
        public void actionPerformed(ActionEvent e) {
            showStartScreen();
        }
    }

    private void setupKeyBindings() {
        InputMap inputMap = this.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = this.getActionMap();

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "moveUp");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "moveDown");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), "moveLeft");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "moveRight");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "restart");

        actionMap.put("moveUp", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                requestDirection(Direction.UP);
            }
        });
        actionMap.put("moveDown", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                requestDirection(Direction.DOWN);
            }
        });
        actionMap.put("moveLeft", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                requestDirection(Direction.LEFT);
            }
        });
        actionMap.put("moveRight", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                requestDirection(Direction.RIGHT);
            }
        });
        actionMap.put("restart", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (gameState == 2) {
                    showStartScreen();
                }
            }
        });
    }
}
