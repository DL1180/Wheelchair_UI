import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Self-Guiding Wheelchair UI — Java Swing
 * Designed for Raspberry Pi 5 vertical touchscreen (720 x 1280 portrait)
 * with automatic primary display detection, borderless fullscreen kiosk mode,
 * and proportional scaling across resolutions. JDK 17+ compatible, zero external JARs.
 */
public class Main {

    // Reference design dimensions used to compute proportional uiScale for any screen resolution
    private static final double REF_DESIGN_W = 480.0;
    private static final double REF_DESIGN_H = 800.0;

    // Health-app color palette
    private static final Color BG_CANVAS = new Color(244, 247, 251);
    private static final Color SURFACE = Color.WHITE;
    private static final Color SURFACE_SUBTLE = new Color(237, 242, 250);
    private static final Color BORDER = new Color(225, 232, 242);

    private static final Color TEXT_PRIMARY = new Color(20, 28, 46);
    private static final Color TEXT_SECONDARY = new Color(78, 93, 120);
    private static final Color TEXT_MUTED = new Color(118, 132, 158);

    private static final Color BRAND_BLUE = new Color(75, 107, 255);
    private static final Color BRAND_BLUE_SOFT = new Color(237, 241, 255);
    private static final Color BRAND_NAVY = new Color(23, 37, 84);

    private static final Color HEALTH_GREEN = new Color(16, 185, 129);
    private static final Color HEALTH_GREEN_SOFT = new Color(236, 253, 245);
    private static final Color HEALTH_GREEN_TEXT = new Color(4, 120, 87);

    private static final Color STOP_RED = new Color(220, 38, 38);
    private static final Color STOP_RED_HOVER = new Color(185, 28, 28);

    private static final String PAGE_HOME = "HOME";
    private static final String PAGE_TRAVEL = "TRAVEL";
    private static final String PAGE_BATTERY = "BATTERY";
    private static final String PAGE_SETTINGS = "SETTINGS";

    private enum NavState { IDLE, NAVIGATING, ARRIVED }

    private static class Destination {
        final String name;
        final String subtitle;
        final String kind;
        final String imageKey;
        final BufferedImage image;

        Destination(String name, String subtitle, String kind, String imageKey) {
            this.name = name;
            this.subtitle = subtitle;
            this.kind = kind;
            this.imageKey = imageKey;
            this.image = loadDestinationImage(imageKey);
        }
    }

    private static BufferedImage loadDestinationImage(String key) {
        return loadImage(
                "assets/" + key + ".png",
                "assets/" + key + ".jpg",
                "assets/" + key + ".jpeg",
                "public/assets/" + key + ".png",
                "public/assets/" + key + ".jpg",
                "../public/assets/" + key + ".png",
                "../public/assets/" + key + ".jpg"
        );
    }

    private static final Map<String, List<Destination>> FLOORS = new LinkedHashMap<>();
    static {
        FLOORS.put("6th Floor", List.of(
                new Destination("Elevators", "", "elevator", "elevators"),
                new Destination("Room 645", "", "lab", "room-645"),
                new Destination("Hallway 1", "", "hallway", "hallway-1"),
                new Destination("Womens Bathroom", "", "bathroom", "womens-bathroom")
        ));
        FLOORS.put("Lobby", List.of(
                new Destination("Front Desk", "", "desk", "front-desk"),
                new Destination("Elevators", "", "elevator", "lobby-elevators"),
                new Destination("Lecture Room", "", "lecture", "lecture-room"),
                new Destination("Common Area", "", "common", "common-area")
        ));
    }

    // Dynamic battery telemetry model (shared by Home and Battery Information pages).
    // Defaults to unavailable until live ESP32 ADS1115/MCP73871 telemetry is received.
    private static final int SOC_UNKNOWN = 255;
    // Provisional UI warning thresholds only. Validate against the installed
    // batteries, load and BMS before relying on these in operation.
    private static final int DRIVE_LOW_SOC_PERCENT = 20;
    private static final int DRIVE_LOW_MV = 24000;
    private static final int LOGIC_LOW_MV = 3400;
    private static final long BATTERY_TELEMETRY_TIMEOUT_NS = 5_000_000_000L;
    private static final Color BATTERY_WARNING = new Color(180, 83, 9);

    private static class BatteryTelemetry {
        boolean controllerConnected = false;
        boolean simulated = false;
        boolean voltagesValid = false;
        int driveMillivolts = -1;
        int driveSocPercent = SOC_UNKNOWN; // 0..100 when validated; 255 / <0 = unavailable
        int logicMillivolts = -1;
        boolean chargerPresent = false;
        boolean charging = false;
        boolean chargeComplete = false;
        boolean chargerFault = false;
        long lastLiveUpdateNanos = 0;

        void resetToUnavailable() {
            controllerConnected = false;
            simulated = false;
            voltagesValid = false;
            driveMillivolts = -1;
            driveSocPercent = SOC_UNKNOWN;
            logicMillivolts = -1;
            chargerPresent = false;
            charging = false;
            chargeComplete = false;
            chargerFault = false;
            lastLiveUpdateNanos = 0;
        }

        void loadSimulatedSample(boolean low) {
            controllerConnected = true;
            simulated = true;
            voltagesValid = true;
            driveMillivolts = low ? 23900 : 26420;
            driveSocPercent = low ? 15 : 85; // Explicit test data, not estimated from voltage.
            logicMillivolts = low ? 3300 : 3860;
            chargerPresent = true;
            charging = !low;
            chargeComplete = false;
            chargerFault = false;
            lastLiveUpdateNanos = 0;
        }

        void applyEsp32Packet(
                boolean connected,
                boolean validVoltages,
                int driveMv,
                int driveSoc,
                int logicMv,
                boolean isChargerPresent,
                boolean isCharging,
                boolean isChargeComplete,
                boolean isChargerFault
        ) {
            controllerConnected = connected;
            simulated = false;
            voltagesValid = connected && validVoltages;
            driveMillivolts = (voltagesValid && driveMv >= 0) ? driveMv : -1;
            driveSocPercent = (connected && driveSoc >= 0 && driveSoc <= 100) ? driveSoc : SOC_UNKNOWN;
            logicMillivolts = (voltagesValid && logicMv >= 0) ? logicMv : -1;
            chargerPresent = connected && isChargerPresent;
            charging = connected && isCharging;
            chargeComplete = connected && isChargeComplete;
            chargerFault = connected && isChargerFault;
            lastLiveUpdateNanos = System.nanoTime();
        }

        boolean hasValidDriveVoltage() {
            return (controllerConnected || simulated) && voltagesValid && driveMillivolts >= 0;
        }

        boolean hasValidLogicVoltage() {
            return (controllerConnected || simulated) && voltagesValid && logicMillivolts >= 0;
        }

        boolean hasValidDriveSoc() {
            return (controllerConnected || simulated) && driveSocPercent >= 0 && driveSocPercent <= 100;
        }

        boolean driveBatteryLow() {
            return (hasValidDriveSoc() && driveSocPercent <= DRIVE_LOW_SOC_PERCENT)
                    || (hasValidDriveVoltage() && driveMillivolts <= DRIVE_LOW_MV);
        }

        boolean logicBatteryLow() {
            return hasValidLogicVoltage() && logicMillivolts <= LOGIC_LOW_MV;
        }

        boolean liveTelemetryExpired() {
            return !simulated && controllerConnected
                    && System.nanoTime() - lastLiveUpdateNanos >= BATTERY_TELEMETRY_TIMEOUT_NS;
        }

        // This is a control-power indication, not a full wheelchair safety check.
        String controlPowerStatus() {
            if (!controllerConnected) return "Unavailable";
            if (logicBatteryLow()) return "Low battery";
            if (chargerFault) return "Check power";
            if (!hasValidLogicVoltage()) return "Unavailable";
            return "Power normal";
        }

        double millivoltsToVolts(int mv) {
            return mv / 1000.0;
        }

        String formatDriveVoltage(String unavailableText) {
            return hasValidDriveVoltage()
                    ? String.format(Locale.US, "%.2f V", millivoltsToVolts(driveMillivolts))
                    : unavailableText;
        }

        String formatLogicVoltage(String unavailableText) {
            return hasValidLogicVoltage()
                    ? String.format(Locale.US, "%.2f V", millivoltsToVolts(logicMillivolts))
                    : unavailableText;
        }

        String formatDriveCharge(String unavailableText) {
            return hasValidDriveSoc() ? driveSocPercent + "%" : unavailableText;
        }

        String formatChargingStatus() {
            if (!controllerConnected && !simulated) {
                return "Unavailable";
            }
            if (!voltagesValid) {
                return "Unknown";
            }
            if (chargerFault) {
                return "Fault";
            }
            if (chargeComplete) {
                return "Complete";
            }
            if (charging) {
                return "Charging";
            }
            if (!chargerPresent) {
                return "Not Connected";
            }
            return "Unknown";
        }
    }

    private final BatteryTelemetry batteryData = new BatteryTelemetry();

    // Display scaling state (initialized dynamically from the primary screen device)
    private double uiScale = 1.0;
    private int screenWidth;
    private int screenHeight;
    private Rectangle primaryBounds;
    private boolean maximizedMode = true;
    private boolean initialMaximizeApplied = false;

    // Frame & navigation state
    private JFrame frame;
    private CardLayout cardLayout;
    private JPanel contentPanel;
    private String activePage = PAGE_HOME;

    // User profile state
    private String userName = "User";
    private String userDob = "";
    private String emergencyName = "";
    private String emergencyPhone = "";
    private BufferedImage userAvatar;

    // Header & Bottom bar widgets
    private AvatarView headerAvatar;
    private JLabel headerGreetingLabel;
    private SettingsIconButton headerSettingsBtn;
    private JPanel stopAlert;
    private JPanel batteryAlert;
    private JLabel batteryAlertTitle;
    private JLabel batteryAlertMessage;
    private BottomTabButton[] bottomTabs;

    // Home widgets
    private RoundedPanel homeReadyCard;
    private JTextArea homeReadyTitle;
    private JLabel homeReadyMeta;
    private JLabel homeDriveChargeVal;
    private JLabel homeDriveChargeSub;
    private RingGaugeView homeDriveGauge;
    private JLabel homeControlStatusVal;
    private JLabel homeControlStatusSub;
    private JLabel homeContactNameLabel;
    private JLabel homeContactPhoneLabel;

    // Battery Information page widgets
    private StatusBannerPanel batteryBanner;
    private JLabel batteryBannerTitle;
    private JLabel batteryBannerSub;
    private JButton batterySimToggleBtn;
    private JLabel batteryEstChargeVal;
    private RingGaugeView batteryEstChargeGauge;
    private JLabel batteryControlStatusVal;

    // Travel widgets
    private String currentFloor = "6th Floor";
    private final Map<String, String> floorSpots = new LinkedHashMap<>();
    private String spot = null;
    private String selectedDest = null;
    private NavState navState = NavState.IDLE;
    private String alreadyHereName = null;

    private JLabel travelFloorHint;
    private JLabel travelDestinationHeading;
    private final Map<String, FloorToggleButton> floorButtons = new LinkedHashMap<>();
    private JPanel destGridPanel;

    // Settings widgets
    private AvatarView settingsAvatarPreview;
    private JTextField nameField;
    private JTextField dobField;
    private JTextField ecNameField;
    private JTextField ecPhoneField;
    private JLabel settingsSavedLabel;

    // Timers
    private javax.swing.Timer navTimer;
    private javax.swing.Timer arriveTimer;
    private javax.swing.Timer hintTimer;
    private static final int DEMO_WAIT_MS = 5000;

    private static void log(String message) {
        System.out.println("[WheelchairUI] " + message);
    }

    public static void main(String[] args) {
        log("Starting application...");
        log("Java=" + System.getProperty("java.version")
                + ", OS=" + System.getProperty("os.name") + " (" + System.getProperty("os.arch") + ")"
                + ", headless=" + GraphicsEnvironment.isHeadless()
                + ", DISPLAY=" + System.getenv("DISPLAY")
                + ", WAYLAND_DISPLAY=" + System.getenv("WAYLAND_DISPLAY"));

        SwingUtilities.invokeLater(() -> {
            log("Initializing Swing on EDT (isEventDispatchThread=" + SwingUtilities.isEventDispatchThread() + ")");
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
                log("LookAndFeel initialized: " + UIManager.getLookAndFeel().getClass().getSimpleName());
            } catch (Exception e) {
                log("Warning: could not set cross-platform LookAndFeel: " + e.getMessage());
            }

            try {
                new Main().createGUI();
            } catch (Throwable t) {
                System.err.println("[WheelchairUI] Fatal error during window initialization:");
                t.printStackTrace();
            }
        });
    }

    // Proportional scaling helpers
    private int s(int basePx) {
        return Math.max(1, (int) Math.round(basePx * uiScale));
    }

    private float sf(float basePx) {
        return (float) (basePx * uiScale);
    }

    private Font uiFont(int style, int baseSize) {
        return new Font("SansSerif", style, s(baseSize));
    }

    private EmptyBorder scaledBorder(int top, int left, int bottom, int right) {
        return new EmptyBorder(s(top), s(left), s(bottom), s(right));
    }

    private static GraphicsDevice resolvePrimaryDevice() {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        GraphicsDevice primary = ge.getDefaultScreenDevice();
        GraphicsDevice[] all = ge.getScreenDevices();
        log("Detected " + all.length + " display device(s):");
        for (int i = 0; i < all.length; i++) {
            GraphicsDevice dev = all[i];
            Rectangle b = dev.getDefaultConfiguration().getBounds();
            DisplayMode dm = dev.getDisplayMode();
            log(String.format(Locale.US,
                    "  [%d] id=%s, bounds=(%d, %d, %dx%d), mode=%dx%d@%dHz%s",
                    i, dev.getIDstring(), b.x, b.y, b.width, b.height,
                    dm.getWidth(), dm.getHeight(), dm.getRefreshRate(),
                    dev == primary ? " [PRIMARY]" : ""));
        }
        if (primary != null) {
            return primary;
        }
        return all.length > 0 ? all[0] : null;
    }

    private void createGUI() {
        log("Loading assets...");
        userAvatar = loadDefaultAvatar();
        log("Default avatar loaded: " + (userAvatar != null));

        GraphicsDevice primaryDevice = resolvePrimaryDevice();
        GraphicsConfiguration primaryConfig = primaryDevice != null
                ? primaryDevice.getDefaultConfiguration()
                : null;
        if (primaryConfig != null) {
            primaryBounds = primaryConfig.getBounds();
        } else {
            Dimension toolkitSize = Toolkit.getDefaultToolkit().getScreenSize();
            primaryBounds = new Rectangle(0, 0, Math.max(1, toolkitSize.width), Math.max(1, toolkitSize.height));
            log("Warning: no GraphicsConfiguration found, using Toolkit screen size=" + primaryBounds);
        }

        screenWidth = Math.max(1, primaryBounds.width);
        screenHeight = Math.max(1, primaryBounds.height);
        uiScale = Math.max(0.5, Math.min(screenWidth / REF_DESIGN_W, screenHeight / REF_DESIGN_H));

        log(String.format(Locale.US,
                "Primary display=%s, bounds=(%d, %d, %dx%d), uiScale=%.3f",
                primaryDevice != null ? primaryDevice.getIDstring() : "default",
                primaryBounds.x, primaryBounds.y, screenWidth, screenHeight, uiScale));

        frame = primaryConfig != null
                ? new JFrame("Wheelchair", primaryConfig)
                : new JFrame("Wheelchair");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        BufferedImage appIcon = loadImage(
                "assets/wheelchair-icon.png",
                "public/assets/wheelchair-icon.png",
                "../public/assets/wheelchair-icon.png"
        );
        if (appIcon != null) {
            frame.setIconImage(appIcon);
        }
        log("App icon loaded: " + (appIcon != null));

        log("Constructing UI pages (Home, Travel, Battery, Settings)...");
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG_CANVAS);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(SURFACE);
        header.add(createTopBar(), BorderLayout.NORTH);
        JPanel alerts = new JPanel();
        alerts.setBackground(SURFACE);
        alerts.setLayout(new BoxLayout(alerts, BoxLayout.Y_AXIS));
        alerts.add(createStopAlert());
        alerts.add(createBatteryAlert());
        header.add(alerts, BorderLayout.CENTER);
        root.add(header, BorderLayout.NORTH);

        cardLayout = new CardLayout();
        contentPanel = new JPanel(cardLayout);
        contentPanel.setBackground(BG_CANVAS);
        contentPanel.add(createHomePage(), PAGE_HOME);
        contentPanel.add(createTravelPage(), PAGE_TRAVEL);
        contentPanel.add(createBatteryPage(), PAGE_BATTERY);
        contentPanel.add(createSettingsPage(), PAGE_SETTINGS);

        root.add(contentPanel, BorderLayout.CENTER);
        root.add(createBottomNav(), BorderLayout.SOUTH);

        frame.setContentPane(root);

        // Allow Escape key to toggle between maximized mode and windowed mode during development
        JRootPane rootPane = frame.getRootPane();
        rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "toggleFullscreen");
        rootPane.getActionMap().put("toggleFullscreen", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggleFullscreenMode();
            }
        });

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                log("WindowEvent.windowOpened fired: initialBounds=" + frame.getBounds()
                        + ", extendedState=" + frame.getExtendedState()
                        + ", isVisible=" + frame.isVisible());
                SwingUtilities.invokeLater(() -> applyInitialMaximize("windowOpened"));
            }
        });

        showPage(PAGE_HOME);
        refreshTravelUI();
        refreshBatteryUI();
        refreshHomeUI();

        // Do not leave old battery readings displayed as live if updates stop.
        javax.swing.Timer batteryFreshnessTimer = new javax.swing.Timer(1000, e -> {
            if (batteryData.liveTelemetryExpired()) {
                batteryData.resetToUnavailable();
                refreshBatteryUI();
            }
        });
        batteryFreshnessTimer.start();

        // Map a standard decorated window cleanly onto the primary display first
        // so Wayland/XWayland renders it reliably before maximizing.
        frame.setUndecorated(false);
        frame.setResizable(true);
        Rectangle initialBounds = computeWindowedBounds(0.92);
        frame.setBounds(initialBounds);
        log("Opening initial window on primary display before maximize: bounds=" + initialBounds);
        frame.validate();
        frame.setVisible(true);
        frame.toFront();
        frame.requestFocusInWindow();
        log("Initial frame shown: isVisible=" + frame.isVisible()
                + ", isDisplayable=" + frame.isDisplayable()
                + ", bounds=" + frame.getBounds());

        // Fallback timer in case windowOpened does not trigger maximization on a WM
        javax.swing.Timer maximizeFallbackTimer = new javax.swing.Timer(150, e -> applyInitialMaximize("fallbackTimer"));
        maximizeFallbackTimer.setRepeats(false);
        maximizeFallbackTimer.start();
    }

    private Rectangle computeWindowedBounds(double scaleFactor) {
        int winW = Math.max(1, (int) Math.round(primaryBounds.width * scaleFactor));
        int winH = Math.max(1, (int) Math.round(primaryBounds.height * scaleFactor));
        int winX = primaryBounds.x + (primaryBounds.width - winW) / 2;
        int winY = primaryBounds.y + (primaryBounds.height - winH) / 2;
        return new Rectangle(winX, winY, winW, winH);
    }

    private void applyInitialMaximize(String source) {
        if (initialMaximizeApplied) {
            return;
        }
        initialMaximizeApplied = true;
        log("Applying initial maximized state from " + source + "...");
        applyWindowMode(true);
    }

    private void applyWindowMode(boolean maximize) {
        maximizedMode = maximize;
        boolean maxSupported = Toolkit.getDefaultToolkit().isFrameStateSupported(JFrame.MAXIMIZED_BOTH);
        log("applyWindowMode(maximize=" + maximize + "), MAXIMIZED_BOTH supported=" + maxSupported);

        if (maximize) {
            if (maxSupported) {
                frame.setExtendedState(frame.getExtendedState() | JFrame.MAXIMIZED_BOTH);
            } else {
                frame.setExtendedState(JFrame.NORMAL);
                frame.setBounds(primaryBounds);
            }
        } else {
            frame.setExtendedState(JFrame.NORMAL);
            Rectangle windowedBounds = computeWindowedBounds(0.88);
            frame.setBounds(windowedBounds);
            log("Switched to windowed mode: bounds=" + windowedBounds);
        }

        frame.validate();
        frame.setVisible(true);
        frame.toFront();
        frame.requestFocusInWindow();
        Toolkit.getDefaultToolkit().sync();

        log("Window state updated: maximized=" + maximizedMode
                + ", extendedState=" + frame.getExtendedState()
                + ", isVisible=" + frame.isVisible()
                + ", bounds=" + frame.getBounds());
    }

    private void toggleFullscreenMode() {
        log("Escape key pressed: toggling maximized mode " + maximizedMode + " -> " + !maximizedMode);
        applyWindowMode(!maximizedMode);
    }

    private static Graphics2D smooth(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g;
    }

    private static BufferedImage loadImage(String... paths) {
        for (String p : paths) {
            try {
                File f = new File(p);
                if (f.exists()) {
                    return ImageIO.read(f);
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static BufferedImage loadDefaultAvatar() {
        return loadImage(
                "assets/person-icon.png",
                "public/assets/person-icon.png",
                "../public/assets/person-icon.png"
        );
    }

    // ============================================================
    // TOP BAR & BOTTOM NAV
    // ============================================================

    private JPanel createTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER),
                scaledBorder(10, 16, 10, 16)
        ));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        left.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                showPage(PAGE_SETTINGS);
            }
        });

        headerAvatar = new AvatarView(s(40));
        headerGreetingLabel = new JLabel("Hi, " + userName);
        headerGreetingLabel.setFont(uiFont(Font.BOLD, 20));
        headerGreetingLabel.setForeground(TEXT_PRIMARY);

        left.add(headerAvatar);
        left.add(Box.createHorizontalStrut(s(12)));
        left.add(headerGreetingLabel);

        headerSettingsBtn = new SettingsIconButton();
        headerSettingsBtn.addActionListener(e ->
                showPage(activePage.equals(PAGE_SETTINGS) ? PAGE_HOME : PAGE_SETTINGS));

        bar.add(left, BorderLayout.WEST);
        bar.add(headerSettingsBtn, BorderLayout.EAST);
        return bar;
    }

    private JPanel createStopAlert() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(SURFACE);
        wrapper.setBorder(scaledBorder(0, 16, 8, 16));

        RoundedPanel banner = new RoundedPanel(s(12), STOP_RED_HOVER, STOP_RED_HOVER,
                new BorderLayout(s(8), 0));
        banner.setBorder(scaledBorder(8, 12, 8, 12));
        JLabel message = new JLabel("\u26A0  STOP PRESSED");
        message.setFont(uiFont(Font.BOLD, 16));
        message.setForeground(Color.WHITE);
        banner.add(message, BorderLayout.CENTER);

        JButton dismiss = new JButton("Dismiss");
        dismiss.setFont(uiFont(Font.BOLD, 12));
        dismiss.setForeground(Color.WHITE);
        dismiss.setBackground(STOP_RED);
        dismiss.setFocusPainted(false);
        dismiss.setBorder(scaledBorder(8, 12, 8, 12));
        dismiss.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        dismiss.addActionListener(e -> setStopAlertVisible(false));
        banner.add(dismiss, BorderLayout.EAST);

        wrapper.add(banner, BorderLayout.CENTER);
        stopAlert = wrapper;
        wrapper.setVisible(false);
        return wrapper;
    }

    private JPanel createBatteryAlert() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(SURFACE);
        wrapper.setBorder(scaledBorder(0, 16, 8, 16));

        RoundedPanel banner = new RoundedPanel(s(12), BATTERY_WARNING, BATTERY_WARNING,
                new BorderLayout());
        banner.setBorder(scaledBorder(8, 12, 8, 12));
        JPanel messages = new JPanel();
        messages.setOpaque(false);
        messages.setLayout(new BoxLayout(messages, BoxLayout.Y_AXIS));
        batteryAlertTitle = new JLabel();
        batteryAlertTitle.setFont(uiFont(Font.BOLD, 15));
        batteryAlertTitle.setForeground(Color.WHITE);
        batteryAlertMessage = new JLabel();
        batteryAlertMessage.setFont(uiFont(Font.PLAIN, 12));
        batteryAlertMessage.setForeground(Color.WHITE);
        messages.add(batteryAlertTitle);
        messages.add(batteryAlertMessage);
        banner.add(messages, BorderLayout.CENTER);
        wrapper.add(banner, BorderLayout.CENTER);
        batteryAlert = wrapper;
        wrapper.setVisible(false);
        return wrapper;
    }

    private void refreshBatteryAlert() {
        if (batteryAlert == null) return;
        boolean driveLow = batteryData.driveBatteryLow();
        boolean controlLow = batteryData.logicBatteryLow();
        boolean fault = batteryData.chargerFault;
        String prefix = batteryData.simulated ? "TEST: " : "";
        if (driveLow && controlLow) {
            batteryAlertTitle.setText(prefix + "BATTERIES LOW");
            batteryAlertMessage.setText("Drive and control batteries: stop safely and recharge.");
        } else if (controlLow) {
            batteryAlertTitle.setText(prefix + "CONTROL BATTERY LOW");
            batteryAlertMessage.setText("Stop safely and recharge.");
        } else if (driveLow) {
            batteryAlertTitle.setText(prefix + "DRIVE BATTERY LOW");
            batteryAlertMessage.setText(fault ? "Recharge and check control power." : "Recharge soon.");
        } else if (fault) {
            batteryAlertTitle.setText(prefix + "CONTROL POWER FAULT");
            batteryAlertMessage.setText("Stop safely and check control power.");
        }
        batteryAlert.setVisible(driveLow || controlLow || fault);
        batteryAlert.getParent().revalidate();
        batteryAlert.getParent().repaint();
    }

    private void setStopAlertVisible(boolean visible) {
        stopAlert.setVisible(visible);
        stopAlert.getParent().revalidate();
        stopAlert.getParent().repaint();
        refreshTravelUI();
    }

    private void handleStopPressed() {
        resetNavigation();
        setStopAlertVisible(true);
    }

    private JPanel createBottomNav() {
        JPanel nav = new JPanel(new GridLayout(1, 3));
        nav.setBackground(SURFACE);
        nav.setPreferredSize(new Dimension(screenWidth, s(68)));
        nav.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER));

        bottomTabs = new BottomTabButton[]{
                new BottomTabButton(PAGE_TRAVEL, "Travel", BottomTabButton.ICON_PIN),
                new BottomTabButton(PAGE_HOME, "Home", BottomTabButton.ICON_HOME),
                new BottomTabButton(PAGE_BATTERY, "Battery", BottomTabButton.ICON_BATTERY)
        };
        for (BottomTabButton tab : bottomTabs) {
            tab.addActionListener(e -> showPage(tab.page));
            nav.add(tab);
        }
        return nav;
    }

    private void showPage(String page) {
        activePage = page;
        cardLayout.show(contentPanel, page);
        headerSettingsBtn.setActive(PAGE_SETTINGS.equals(page));
        for (BottomTabButton tab : bottomTabs) {
            tab.setActive(tab.page.equals(page));
        }
        if (PAGE_HOME.equals(page)) {
            refreshHomeUI();
        }
    }

    // ============================================================
    // HOME PAGE
    // ============================================================

    private JPanel createHomePage() {
        JPanel page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBackground(BG_CANVAS);
        page.setBorder(scaledBorder(18, 16, 18, 16));

        // 1. Ready to Go?
        page.add(sectionHeading("Ready to Go?"));
        page.add(Box.createVerticalStrut(s(10)));

        int readyHeight = s(164);
        homeReadyCard = new RoundedPanel(s(22), SURFACE, BORDER, new BorderLayout(s(14), 0));
        homeReadyCard.setBorder(scaledBorder(22, 20, 22, 18));
        homeReadyCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, readyHeight));
        homeReadyCard.setPreferredSize(new Dimension(screenWidth - s(32), readyHeight));
        homeReadyCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter openTravelListener = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                showPage(PAGE_TRAVEL);
            }
        };
        homeReadyCard.addMouseListener(openTravelListener);

        homeReadyTitle = new JTextArea("Tap to choose a destination");
        homeReadyTitle.setFont(uiFont(Font.BOLD, 19));
        homeReadyTitle.setForeground(TEXT_PRIMARY);
        homeReadyTitle.setLineWrap(true);
        homeReadyTitle.setWrapStyleWord(true);
        homeReadyTitle.setEditable(false);
        homeReadyTitle.setFocusable(false);
        homeReadyTitle.setOpaque(false);
        homeReadyTitle.setBorder(null);
        homeReadyTitle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        homeReadyTitle.addMouseListener(openTravelListener);

        homeReadyMeta = new JLabel(currentFloor + " · Hallway");
        homeReadyMeta.setFont(uiFont(Font.PLAIN, 14));
        homeReadyMeta.setForeground(TEXT_SECONDARY);
        homeReadyMeta.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        homeReadyMeta.addMouseListener(openTravelListener);

        JPanel readyText = new JPanel(new BorderLayout(0, s(8)));
        readyText.setOpaque(false);
        readyText.setBorder(scaledBorder(16, 0, 12, 0));
        readyText.add(homeReadyTitle, BorderLayout.CENTER);
        readyText.add(homeReadyMeta, BorderLayout.SOUTH);
        readyText.addMouseListener(openTravelListener);

        MapGraphicView mapGraphic = new MapGraphicView();
        mapGraphic.addMouseListener(openTravelListener);

        homeReadyCard.add(readyText, BorderLayout.CENTER);
        homeReadyCard.add(mapGraphic, BorderLayout.EAST);
        page.add(homeReadyCard);
        page.add(Box.createVerticalStrut(s(20)));

        // 2. Compressed Battery Summary (reads dynamically from shared batteryData)
        JPanel batteryHeader = new JPanel(new BorderLayout());
        batteryHeader.setOpaque(false);
        batteryHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(32)));
        batteryHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        batteryHeader.add(sectionSubHeading("Battery Summary"), BorderLayout.WEST);

        JButton seeMoreBtn = new JButton("See more >");
        seeMoreBtn.setFont(uiFont(Font.BOLD, 14));
        seeMoreBtn.setForeground(BRAND_BLUE);
        seeMoreBtn.setContentAreaFilled(false);
        seeMoreBtn.setBorderPainted(false);
        seeMoreBtn.setFocusPainted(false);
        seeMoreBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        seeMoreBtn.addActionListener(e -> showPage(PAGE_BATTERY));
        batteryHeader.add(seeMoreBtn, BorderLayout.EAST);

        page.add(batteryHeader);
        page.add(Box.createVerticalStrut(s(10)));

        JPanel summaryRow = new JPanel(new GridLayout(1, 2, s(12), 0));
        summaryRow.setOpaque(false);
        summaryRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(96)));
        summaryRow.setPreferredSize(new Dimension(screenWidth - s(32), s(96)));
        summaryRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        homeDriveChargeVal = new JLabel("--");
        homeDriveChargeSub = new JLabel("Unavailable");
        homeDriveGauge = new RingGaugeView(-1.0, s(42));
        summaryRow.add(createCompactMetricCard("Drive Battery", homeDriveChargeVal, homeDriveChargeSub, homeDriveGauge));

        homeControlStatusVal = new JLabel("Unavailable");
        homeControlStatusSub = new JLabel("");
        summaryRow.add(createCompactMetricCard("Control System", homeControlStatusVal, homeControlStatusSub, null));

        page.add(summaryRow);
        page.add(Box.createVerticalStrut(s(20)));

        // 3. Emergency Contact (uniform 20px spacing)
        page.add(sectionSubHeading("Emergency Contact"));
        page.add(Box.createVerticalStrut(s(10)));

        RoundedPanel contactCard = new RoundedPanel(s(18), SURFACE, BORDER, new BorderLayout(s(12), 0));
        contactCard.setBorder(scaledBorder(14, 16, 14, 16));
        contactCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(76)));
        contactCard.setPreferredSize(new Dimension(screenWidth - s(32), s(76)));
        contactCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        contactCard.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                showPage(PAGE_SETTINGS);
            }
        });

        JPanel contactText = new JPanel();
        contactText.setOpaque(false);
        contactText.setLayout(new BoxLayout(contactText, BoxLayout.Y_AXIS));

        homeContactNameLabel = new JLabel("No emergency contact set");
        homeContactNameLabel.setFont(uiFont(Font.BOLD, 16));
        homeContactNameLabel.setForeground(TEXT_PRIMARY);

        homeContactPhoneLabel = new JLabel("Tap to add contact info in Settings");
        homeContactPhoneLabel.setFont(uiFont(Font.PLAIN, 13));
        homeContactPhoneLabel.setForeground(TEXT_SECONDARY);

        contactText.add(homeContactNameLabel);
        contactText.add(Box.createVerticalStrut(s(2)));
        contactText.add(homeContactPhoneLabel);

        JLabel chevron = new JLabel(">");
        chevron.setFont(uiFont(Font.BOLD, 16));
        chevron.setForeground(TEXT_MUTED);

        contactCard.add(contactText, BorderLayout.CENTER);
        contactCard.add(chevron, BorderLayout.EAST);
        page.add(contactCard);

        page.add(Box.createVerticalGlue());
        return page;
    }

    private JPanel createCompactMetricCard(String label, JLabel valLabel, JLabel subLabel, JComponent rightGraphic) {
        RoundedPanel card = new RoundedPanel(s(18), SURFACE, BORDER, new BorderLayout(s(8), 0));
        card.setBorder(scaledBorder(12, 14, 12, 14));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

        JLabel l = new JLabel(label);
        l.setFont(uiFont(Font.BOLD, 12));
        l.setForeground(TEXT_MUTED);

        valLabel.setFont(uiFont(Font.BOLD, 21));
        valLabel.setForeground(TEXT_PRIMARY);

        subLabel.setFont(uiFont(Font.PLAIN, 12));
        subLabel.setForeground(TEXT_SECONDARY);

        info.add(l);
        info.add(Box.createVerticalStrut(s(2)));
        info.add(valLabel);
        info.add(Box.createVerticalStrut(s(2)));
        info.add(subLabel);

        card.add(info, BorderLayout.CENTER);
        if (rightGraphic != null) card.add(rightGraphic, BorderLayout.EAST);
        return card;
    }

    private void refreshHomeUI() {
        String locSummary = (navState == NavState.NAVIGATING && selectedDest != null)
                ? "Heading to " + selectedDest
                : (spot != null ? "At " + spot : "Hallway");
        homeReadyTitle.setText(navState == NavState.NAVIGATING && selectedDest != null
                ? "Navigating to " + selectedDest
                : "Tap to choose a destination");
        homeReadyMeta.setText(currentFloor + " · " + locSummary);
        if (homeReadyCard != null) {
            homeReadyCard.revalidate();
            homeReadyCard.repaint();
        }

        String ecN = emergencyName.trim();
        String ecP = emergencyPhone.trim();
        homeContactNameLabel.setText(ecN.isEmpty() ? "No emergency contact set" : ecN);
        homeContactPhoneLabel.setText(ecP.isEmpty() ? "Tap to add contact info in Settings" : ecP);

        refreshBatteryUI();
    }

    // ============================================================
    // TRAVEL PAGE (Zero scroll to STOP)
    // ============================================================

    private JPanel createTravelPage() {
        JPanel page = new JPanel(new BorderLayout(0, s(12)));
        page.setBackground(BG_CANVAS);
        page.setBorder(scaledBorder(14, 16, 14, 16));

        // 1. Site Location card (6th Floor / Lobby)
        RoundedPanel siteCard = new RoundedPanel(s(18), SURFACE, BORDER, new BorderLayout(0, s(8)));
        siteCard.setBorder(scaledBorder(12, 14, 12, 14));

        JPanel siteHeader = new JPanel(new BorderLayout());
        siteHeader.setOpaque(false);
        JLabel siteTitle = new JLabel("Site Location");
        siteTitle.setFont(uiFont(Font.BOLD, 16));
        siteTitle.setForeground(TEXT_PRIMARY);
        travelFloorHint = new JLabel(currentFloor);
        travelFloorHint.setFont(uiFont(Font.BOLD, 13));
        travelFloorHint.setForeground(TEXT_MUTED);
        siteHeader.add(siteTitle, BorderLayout.WEST);
        siteHeader.add(travelFloorHint, BorderLayout.EAST);

        JPanel floorGrid = new JPanel(new GridLayout(1, 2, s(10), 0));
        floorGrid.setOpaque(false);
        for (String floor : FLOORS.keySet()) {
            FloorToggleButton btn = new FloorToggleButton(floor);
            btn.addActionListener(e -> changeFloor(floor));
            floorButtons.put(floor, btn);
            floorGrid.add(btn);
        }

        siteCard.add(siteHeader, BorderLayout.NORTH);
        siteCard.add(floorGrid, BorderLayout.CENTER);
        page.add(siteCard, BorderLayout.NORTH);

        // 2. Center: Where would you like to go? (2x2 grid expands smoothly)
        JPanel centerWrap = new JPanel(new BorderLayout(0, s(10)));
        centerWrap.setOpaque(false);
        travelDestinationHeading = sectionSubHeading("Where would you like to go?");
        centerWrap.add(travelDestinationHeading, BorderLayout.NORTH);

        destGridPanel = new JPanel(new GridLayout(2, 2, s(12), s(12)));
        destGridPanel.setOpaque(false);
        centerWrap.add(destGridPanel, BorderLayout.CENTER);
        page.add(centerWrap, BorderLayout.CENTER);

        // 3. Bottom stack: Open whitespace spacer + scaled STOP button
        JPanel bottomStack = new JPanel();
        bottomStack.setOpaque(false);
        bottomStack.setLayout(new BoxLayout(bottomStack, BoxLayout.Y_AXIS));

        JPanel whitespaceSpacer = new JPanel();
        whitespaceSpacer.setOpaque(false);
        whitespaceSpacer.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(44)));
        whitespaceSpacer.setPreferredSize(new Dimension(screenWidth - s(32), s(44)));
        whitespaceSpacer.setAlignmentX(Component.LEFT_ALIGNMENT);

        StopButton stopBtn = new StopButton();
        stopBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        stopBtn.addActionListener(e -> handleStopPressed());

        bottomStack.add(whitespaceSpacer);
        bottomStack.add(Box.createVerticalStrut(s(10)));
        bottomStack.add(stopBtn);

        page.add(bottomStack, BorderLayout.SOUTH);
        return page;
    }

    private void changeFloor(String floor) {
        if (navState == NavState.NAVIGATING) return;
        if (!FLOORS.containsKey(floor)) return;
        floorSpots.put(currentFloor, spot);
        currentFloor = floor;
        spot = floorSpots.get(floor);
        resetNavigation();
    }

    private void selectDestination(Destination dest) {
        if (stopAlert.isVisible() || navState != NavState.IDLE) return;

        if (dest.name.equals(spot)) {
            alreadyHereName = dest.name;
            refreshTravelUI();
            if (hintTimer != null) hintTimer.stop();
            hintTimer = new javax.swing.Timer(2000, e -> {
                alreadyHereName = null;
                refreshTravelUI();
            });
            hintTimer.setRepeats(false);
            hintTimer.start();
            return;
        }

        alreadyHereName = null;
        selectedDest = dest.name;
        navState = NavState.NAVIGATING;
        spot = null;
        refreshTravelUI();
        refreshHomeUI();

        if (navTimer != null) navTimer.stop();
        if (arriveTimer != null) arriveTimer.stop();

        navTimer = new javax.swing.Timer(DEMO_WAIT_MS, e -> {
            spot = dest.name;
            navState = NavState.ARRIVED;
            refreshTravelUI();
            refreshHomeUI();

            arriveTimer = new javax.swing.Timer(3000, ev -> resetNavigation());
            arriveTimer.setRepeats(false);
            arriveTimer.start();
        });
        navTimer.setRepeats(false);
        navTimer.start();
    }

    private void resetNavigation() {
        if (navTimer != null) navTimer.stop();
        if (arriveTimer != null) arriveTimer.stop();
        selectedDest = null;
        navState = NavState.IDLE;
        alreadyHereName = null;
        refreshTravelUI();
        refreshHomeUI();
    }

    private void refreshTravelUI() {
        boolean stopLocked = stopAlert.isVisible();
        travelDestinationHeading.setText(stopLocked ? "Dismiss STOP to continue" : "Where would you like to go?");
        travelFloorHint.setText(navState == NavState.NAVIGATING ? "Locked during trip" : currentFloor);
        for (Map.Entry<String, FloorToggleButton> entry : floorButtons.entrySet()) {
            entry.getValue().setActive(entry.getKey().equals(currentFloor));
            entry.getValue().setEnabled(navState != NavState.NAVIGATING);
        }

        destGridPanel.removeAll();
        List<Destination> destinations = FLOORS.get(currentFloor);
        if (destinations != null) {
            for (Destination d : destinations) {
                boolean isSel = d.name.equals(selectedDest);
                boolean isHere = d.name.equals(spot) && navState == NavState.IDLE;
                DestinationTile tile = new DestinationTile(d, isSel, isHere);
                tile.setEnabled(!stopLocked && navState == NavState.IDLE);
                if (stopLocked) tile.setCursor(Cursor.getDefaultCursor());
                tile.addActionListener(e -> selectDestination(d));
                destGridPanel.add(tile);
            }
        }
        destGridPanel.revalidate();
        destGridPanel.repaint();
    }

    // ============================================================
    // BATTERY PAGE (Drive Battery + Logic Battery Supply)
    // ============================================================

    /**
     * Future ESP32/ROS2 telemetry hook: safe to call from any thread.
     * Converts drive & logic mV readings on display and leaves unvalidated SoC (255) as Unavailable.
     */
    public void updateFromEsp32(
            boolean connected,
            boolean validVoltages,
            int driveMv,
            int driveSocPercent,
            int logicMv,
            boolean chargerPresent,
            boolean charging,
            boolean chargeComplete,
            boolean chargerFault
    ) {
        SwingUtilities.invokeLater(() -> {
            batteryData.applyEsp32Packet(
                    connected, validVoltages, driveMv, driveSocPercent, logicMv,
                    chargerPresent, charging, chargeComplete, chargerFault
            );
            refreshBatteryUI();
        });
    }

    private JPanel createBatteryPage() {
        JPanel page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBackground(BG_CANVAS);
        page.setBorder(scaledBorder(18, 16, 18, 16));

        JPanel headingRow = new JPanel(new BorderLayout());
        headingRow.setOpaque(false);
        headingRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(34)));
        headingRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        headingRow.add(sectionHeading("Battery Information"), BorderLayout.WEST);

        batterySimToggleBtn = new JButton("Test: Off");
        batterySimToggleBtn.setFont(uiFont(Font.BOLD, 12));
        batterySimToggleBtn.setForeground(BRAND_BLUE);
        batterySimToggleBtn.setContentAreaFilled(false);
        batterySimToggleBtn.setBorderPainted(false);
        batterySimToggleBtn.setFocusPainted(false);
        batterySimToggleBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        batterySimToggleBtn.addActionListener(e -> toggleBatterySimulation());
        headingRow.add(batterySimToggleBtn, BorderLayout.EAST);

        page.add(headingRow);
        page.add(Box.createVerticalStrut(s(10)));

        // Controller connection & telemetry validity banner
        batteryBanner = new StatusBannerPanel();
        batteryBanner.setBorder(scaledBorder(12, 14, 12, 14));
        batteryBanner.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(62)));
        batteryBanner.setPreferredSize(new Dimension(screenWidth - s(32), s(62)));
        batteryBanner.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel bannerStack = new JPanel();
        bannerStack.setOpaque(false);
        bannerStack.setLayout(new BoxLayout(bannerStack, BoxLayout.Y_AXIS));
        batteryBannerTitle = new JLabel("Battery status unavailable");
        batteryBannerTitle.setFont(uiFont(Font.BOLD, 14));
        batteryBannerSub = new JLabel("Waiting for battery readings");
        batteryBannerSub.setFont(uiFont(Font.PLAIN, 12));
        bannerStack.add(batteryBannerTitle);
        bannerStack.add(Box.createVerticalStrut(s(2)));
        bannerStack.add(batteryBannerSub);
        batteryBanner.add(bannerStack, BorderLayout.CENTER);

        page.add(batteryBanner);
        page.add(Box.createVerticalStrut(s(16)));

        // Two user-facing cards; raw voltages and charger flags remain in batteryData.
        JPanel batteryCards = new JPanel(new GridLayout(2, 1, 0, s(12)));
        batteryCards.setOpaque(false);
        batteryCards.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(248)));
        batteryCards.setPreferredSize(new Dimension(screenWidth - s(32), s(248)));
        batteryCards.setAlignmentX(Component.LEFT_ALIGNMENT);

        batteryEstChargeVal = new JLabel("Unavailable");
        batteryEstChargeGauge = new RingGaugeView(-1.0, s(48));
        batteryCards.add(createBatteryInfoCard(
                "Drive Battery", batteryEstChargeVal, batteryEstChargeGauge));

        batteryControlStatusVal = new JLabel("Unavailable");
        batteryCards.add(createBatteryInfoCard(
                "Control System", batteryControlStatusVal, null));

        page.add(batteryCards);
        page.add(Box.createVerticalGlue());
        return page;
    }

    private void toggleBatterySimulation() {
        // Off -> normal sample -> low sample -> off. Never present samples as live.
        if (!batteryData.simulated) {
            batteryData.loadSimulatedSample(false);
        } else if (!batteryData.driveBatteryLow()) {
            batteryData.loadSimulatedSample(true);
        } else {
            batteryData.resetToUnavailable();
        }
        refreshBatteryUI();
    }

    private void refreshBatteryUI() {
        boolean sim = batteryData.simulated;
        boolean conn = batteryData.controllerConnected;
        boolean driveLow = batteryData.driveBatteryLow();
        String driveCharge = batteryData.formatDriveCharge("Unavailable");
        String controlStatus = batteryData.controlPowerStatus();
        Color controlColor = batteryData.logicBatteryLow() || batteryData.chargerFault
                ? BATTERY_WARNING
                : "Power normal".equals(controlStatus) ? HEALTH_GREEN_TEXT : TEXT_SECONDARY;
        Color driveColor = driveLow ? BATTERY_WARNING : TEXT_PRIMARY;

        double socFraction = batteryData.hasValidDriveSoc()
                ? (batteryData.driveSocPercent / 100.0) : -1.0;

        // Home and Battery Information always use the same telemetry.
        if (homeDriveChargeVal != null) {
            homeDriveChargeVal.setText(batteryData.formatDriveCharge("--"));
            homeDriveChargeVal.setForeground(driveColor);
            homeDriveChargeSub.setText(sim ? "Test data" : driveLow ? "Low battery" :
                    batteryData.hasValidDriveSoc() ? "" : "Unavailable");
            homeDriveGauge.setSoc(socFraction);
        }
        if (homeControlStatusVal != null) {
            homeControlStatusVal.setText(controlStatus);
            homeControlStatusVal.setFont(uiFont(Font.BOLD, 16));
            homeControlStatusVal.setForeground(controlColor);
            homeControlStatusSub.setText(sim ? "Test data" : "");
        }

        if (batteryBanner != null) {
            if (sim) {
                batteryBanner.setColors(BRAND_BLUE_SOFT, BRAND_BLUE);
                batteryBannerTitle.setForeground(BRAND_NAVY);
                batteryBannerSub.setForeground(BRAND_BLUE);
                batteryBannerTitle.setText("SIMULATED TEST DATA");
                batteryBannerSub.setText("Not live battery readings");
                batterySimToggleBtn.setText(driveLow ? "Test: Low" : "Test: Normal");
            } else if (conn && (batteryData.hasValidDriveSoc()
                    || batteryData.hasValidDriveVoltage() || batteryData.hasValidLogicVoltage())) {
                batteryBanner.setColors(SURFACE_SUBTLE, BORDER);
                batteryBannerTitle.setForeground(TEXT_PRIMARY);
                batteryBannerSub.setForeground(TEXT_SECONDARY);
                batteryBannerTitle.setText("Battery readings available");
                batteryBannerSub.setText(batteryData.hasValidDriveSoc()
                        ? "Live battery data" : "Charge percentage unavailable");
                batterySimToggleBtn.setText("Test: Off");
            } else {
                batteryBanner.setColors(SURFACE, BORDER);
                batteryBannerTitle.setForeground(TEXT_PRIMARY);
                batteryBannerSub.setForeground(TEXT_SECONDARY);
                batteryBannerTitle.setText("Battery status unavailable");
                batteryBannerSub.setText("Waiting for battery readings");
                batterySimToggleBtn.setText("Test: Off");
            }
        }

        if (batteryEstChargeVal != null) {
            batteryEstChargeVal.setText(driveCharge);
            batteryEstChargeVal.setForeground(driveColor);
            batteryEstChargeVal.setFont(uiFont(Font.BOLD, batteryData.hasValidDriveSoc() ? 24 : 20));
            batteryEstChargeGauge.setSoc(socFraction);
        }
        if (batteryControlStatusVal != null) {
            batteryControlStatusVal.setText(controlStatus);
            batteryControlStatusVal.setForeground(controlColor);
            batteryControlStatusVal.setFont(uiFont(Font.BOLD, 20));
        }
        refreshBatteryAlert();
    }

    private JPanel createBatteryInfoCard(String title, JLabel valLabel, JComponent accessory) {
        RoundedPanel card = new RoundedPanel(s(20), SURFACE, BORDER, new BorderLayout(s(8), s(10)));
        card.setBorder(scaledBorder(16, 16, 16, 16));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(uiFont(Font.BOLD, 13));
        titleLbl.setForeground(TEXT_MUTED);
        card.add(titleLbl, BorderLayout.NORTH);

        JPanel bottom = new JPanel(new BorderLayout(s(8), 0));
        bottom.setOpaque(false);

        JPanel valWrap = new JPanel();
        valWrap.setOpaque(false);
        valWrap.setLayout(new BoxLayout(valWrap, BoxLayout.Y_AXIS));
        valLabel.setFont(uiFont(Font.BOLD, 20));
        valLabel.setForeground(TEXT_PRIMARY);
        valWrap.add(Box.createVerticalGlue());
        valWrap.add(valLabel);


        bottom.add(valWrap, BorderLayout.CENTER);
        if (accessory != null) {
            bottom.add(accessory, BorderLayout.EAST);
        }
        card.add(bottom, BorderLayout.CENTER);
        return card;
    }

    // ============================================================
    // SETTINGS PAGE (User Settings: Upload Image, Name, DOB, Emergency Contact)
    // ============================================================

    private JPanel createSettingsPage() {
        JPanel page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBackground(BG_CANVAS);
        page.setBorder(scaledBorder(18, 16, 18, 16));

        page.add(sectionHeading("User Settings"));
        page.add(Box.createVerticalStrut(s(14)));

        RoundedPanel formCard = new RoundedPanel(s(22), SURFACE, BORDER, new BorderLayout());
        formCard.setBorder(scaledBorder(20, 18, 20, 18));
        formCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(500)));
        formCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // Photo row
        JPanel photoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, s(14), 0));
        photoRow.setOpaque(false);
        photoRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        settingsAvatarPreview = new AvatarView(s(54));
        SecondaryButton uploadBtn = new SecondaryButton("Choose Photo");
        uploadBtn.addActionListener(e -> chooseProfileImage());
        photoRow.add(settingsAvatarPreview);
        photoRow.add(uploadBtn);

        stack.add(photoRow);
        stack.add(Box.createVerticalStrut(s(16)));

        nameField = addFormField(stack, "Name", userName);
        dobField = addFormField(stack, "DOB (YYYY-MM-DD)", userDob);
        ecNameField = addFormField(stack, "Emergency Contact", emergencyName);
        ecPhoneField = addFormField(stack, "Emergency Contact Phone", emergencyPhone);

        JPanel saveRow = new JPanel(new FlowLayout(FlowLayout.LEFT, s(12), 0));
        saveRow.setOpaque(false);
        saveRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        PrimaryButton saveBtn = new PrimaryButton("Save Profile");
        saveBtn.addActionListener(e -> saveProfile());
        settingsSavedLabel = new JLabel("");
        settingsSavedLabel.setFont(uiFont(Font.BOLD, 14));
        settingsSavedLabel.setForeground(HEALTH_GREEN_TEXT);

        saveRow.add(saveBtn);
        saveRow.add(settingsSavedLabel);
        stack.add(saveRow);

        formCard.add(stack, BorderLayout.CENTER);
        page.add(formCard);
        page.add(Box.createVerticalGlue());
        return page;
    }

    private JTextField addFormField(JPanel parent, String labelText, String initialValue) {
        JLabel label = new JLabel(labelText);
        label.setFont(uiFont(Font.BOLD, 13));
        label.setForeground(TEXT_SECONDARY);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        JTextField field = new JTextField(initialValue);
        field.setFont(uiFont(Font.PLAIN, 15));
        field.setBackground(SURFACE);
        field.setForeground(TEXT_PRIMARY);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                scaledBorder(6, 12, 6, 12)
        ));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, s(42)));
        field.setPreferredSize(new Dimension(screenWidth - s(80), s(42)));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);

        parent.add(label);
        parent.add(Box.createVerticalStrut(s(4)));
        parent.add(field);
        parent.add(Box.createVerticalStrut(s(12)));
        return field;
    }

    private void chooseProfileImage() {
        File selectedFile = null;
        try {
            // Native OS file dialog (modern GTK picker on Ubuntu)
            FileDialog fd = new FileDialog(frame, "Choose Profile Photo", FileDialog.LOAD);
            fd.setFilenameFilter((dir, name) -> {
                String lower = name.toLowerCase(Locale.US);
                return lower.endsWith(".png") || lower.endsWith(".jpg")
                        || lower.endsWith(".jpeg") || lower.endsWith(".webp");
            });
            fd.setVisible(true);
            String dir = fd.getDirectory();
            String file = fd.getFile();
            if (dir != null && file != null) {
                selectedFile = new File(dir, file);
            }
        } catch (Exception ex) {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("Images", "png", "jpg", "jpeg"));
            if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                selectedFile = chooser.getSelectedFile();
            }
        }

        if (selectedFile != null) {
            try {
                BufferedImage img = ImageIO.read(selectedFile);
                if (img != null) {
                    userAvatar = img;
                    headerAvatar.repaint();
                    settingsAvatarPreview.repaint();
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void saveProfile() {
        String n = nameField.getText().trim();
        userName = n.isEmpty() ? "User" : n;
        userDob = dobField.getText().trim();
        emergencyName = ecNameField.getText().trim();
        emergencyPhone = ecPhoneField.getText().trim();

        headerGreetingLabel.setText("Hi, " + userName);
        refreshHomeUI();

        settingsSavedLabel.setText("Saved");
        javax.swing.Timer t = new javax.swing.Timer(2000, e -> settingsSavedLabel.setText(""));
        t.setRepeats(false);
        t.start();
    }

    // ============================================================
    // HELPERS & CUSTOM SWING COMPONENTS (Proportionally Scaled)
    // ============================================================

    private JLabel sectionHeading(String text) {
        JLabel l = new JLabel(text);
        l.setFont(uiFont(Font.BOLD, 22));
        l.setForeground(TEXT_PRIMARY);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JLabel sectionSubHeading(String text) {
        JLabel l = new JLabel(text);
        l.setFont(uiFont(Font.BOLD, 18));
        l.setForeground(TEXT_PRIMARY);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private static class RoundedPanel extends JPanel {
        private final int radius;
        private final Color fill;
        private final Color stroke;

        RoundedPanel(int radius, Color fill, Color stroke, LayoutManager layout) {
            super(layout);
            this.radius = radius;
            this.fill = fill;
            this.stroke = stroke;
            setOpaque(false);
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            RoundRectangle2D r = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, radius, radius);
            g.setColor(fill);
            g.fill(r);
            g.setColor(stroke);
            g.draw(r);
            g.dispose();
        }
    }

    private class StatusBannerPanel extends JPanel {
        private Color fill = SURFACE;
        private Color stroke = BORDER;

        StatusBannerPanel() {
            super(new BorderLayout());
            setOpaque(false);
        }

        void setColors(Color fill, Color stroke) {
            this.fill = fill;
            this.stroke = stroke;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            int rPx = s(16);
            RoundRectangle2D r = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, rPx, rPx);
            g.setColor(fill);
            g.fill(r);
            g.setColor(stroke);
            g.draw(r);
            g.dispose();
        }
    }

    private class AvatarView extends JComponent {
        private final int size;

        AvatarView(int size) {
            this.size = size;
            Dimension d = new Dimension(size, size);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            Shape circle = new Ellipse2D.Double(0, 0, size, size);
            if (userAvatar != null) {
                g.setClip(circle);
                int imgW = userAvatar.getWidth();
                int imgH = userAvatar.getHeight();
                int cropSize = Math.min(imgW, imgH);
                int sx = (imgW - cropSize) / 2;
                int sy = (imgH - cropSize) / 2;

                // Center-crop to square and progressively downscale with bicubic filtering
                BufferedImage current = userAvatar.getSubimage(sx, sy, cropSize, cropSize);
                int curSize = cropSize;
                while (curSize / 2 >= size) {
                    int nextSize = curSize / 2;
                    BufferedImage tmp = new BufferedImage(nextSize, nextSize, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D tg = tmp.createGraphics();
                    tg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    tg.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    tg.drawImage(current, 0, 0, nextSize, nextSize, null);
                    tg.dispose();
                    current = tmp;
                    curSize = nextSize;
                }
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.drawImage(current, 0, 0, size, size, null);
            } else {
                g.setColor(BRAND_BLUE);
                g.fill(circle);
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(size * 0.34, size * 0.22, size * 0.32, size * 0.32));
                g.fill(new Arc2D.Double(size * 0.20, size * 0.58, size * 0.60, size * 0.48, 0, 180, Arc2D.CHORD));
            }
            g.dispose();
        }
    }

    private class SettingsIconButton extends JButton {
        private boolean active;

        SettingsIconButton() {
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setPreferredSize(new Dimension(s(44), s(44)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setActive(boolean a) {
            active = a;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            double rad = s(14);
            RoundRectangle2D r = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, rad, rad);
            g.setColor(active ? BRAND_BLUE_SOFT : SURFACE);
            g.fill(r);
            g.setColor(active ? BRAND_BLUE : BORDER);
            g.draw(r);

            double cx = getWidth() / 2.0, cy = getHeight() / 2.0;
            g.setColor(active ? BRAND_BLUE : TEXT_SECONDARY);
            g.setStroke(new BasicStroke(sf(1.8f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            // Continuous 8-tooth cog gear outline (replaces radial sun rays)
            int teeth = 8;
            double step = (Math.PI * 2.0) / teeth;
            double rOuter = sf(9.5f);
            double rInner = sf(6.8f);
            double rHole = sf(3.1f);
            Path2D gear = new Path2D.Double();
            for (int i = 0; i < teeth; i++) {
                double base = i * step;
                double a0 = base - step * 0.25;
                double a1 = base - step * 0.14;
                double a2 = base + step * 0.14;
                double a3 = base + step * 0.25;
                double x0 = cx + Math.cos(a0) * rInner, y0 = cy + Math.sin(a0) * rInner;
                double x1 = cx + Math.cos(a1) * rOuter, y1 = cy + Math.sin(a1) * rOuter;
                double x2 = cx + Math.cos(a2) * rOuter, y2 = cy + Math.sin(a2) * rOuter;
                double x3 = cx + Math.cos(a3) * rInner, y3 = cy + Math.sin(a3) * rInner;
                if (i == 0) {
                    gear.moveTo(x0, y0);
                } else {
                    gear.lineTo(x0, y0);
                }
                gear.lineTo(x1, y1);
                gear.lineTo(x2, y2);
                gear.lineTo(x3, y3);
            }
            gear.closePath();
            g.draw(gear);
            g.draw(new Ellipse2D.Double(cx - rHole, cy - rHole, rHole * 2.0, rHole * 2.0));
            g.dispose();
        }
    }

    private class BottomTabButton extends JButton {
        static final int ICON_PIN = 0, ICON_HOME = 1, ICON_BATTERY = 2;
        final String page;
        private final String label;
        private final int iconType;
        private boolean active;

        BottomTabButton(String page, String label, int iconType) {
            this.page = page;
            this.label = label;
            this.iconType = iconType;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setActive(boolean a) {
            active = a;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            Color fg = active ? BRAND_BLUE : TEXT_MUTED;
            g.setColor(fg);
            g.setStroke(new BasicStroke(sf(2f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            double cx = getWidth() / 2.0;
            double cy = s(22);
            if (iconType == ICON_PIN) {
                Path2D p = new Path2D.Double();
                p.moveTo(cx, cy + s(9));
                p.curveTo(cx - s(8), cy + s(2), cx - s(8), cy - s(9), cx, cy - s(9));
                p.curveTo(cx + s(8), cy - s(9), cx + s(8), cy + s(2), cx, cy + s(9));
                g.draw(p);
                g.draw(new Ellipse2D.Double(cx - s(2), cy - s(4), s(5), s(5)));
            } else if (iconType == ICON_HOME) {
                Path2D h = new Path2D.Double();
                h.moveTo(cx, cy - s(9));
                h.lineTo(cx + s(9), cy - s(1));
                h.lineTo(cx + s(7), cy - s(1));
                h.lineTo(cx + s(7), cy + s(8));
                h.lineTo(cx - s(7), cy + s(8));
                h.lineTo(cx - s(7), cy - s(1));
                h.lineTo(cx - s(9), cy - s(1));
                h.closePath();
                g.draw(h);
            } else {
                g.draw(new RoundRectangle2D.Double(cx - s(10), cy - s(6), s(18), s(12), s(3), s(3)));
                g.fill(new Rectangle2D.Double(cx + s(8), cy - s(2), s(3), s(5)));
                g.fill(new Rectangle2D.Double(cx - s(7), cy - s(3), s(7), s(6)));
            }

            g.setFont(uiFont(Font.BOLD, 12));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(label, (getWidth() - fm.stringWidth(label)) / 2, getHeight() - s(12));
            g.dispose();
        }
    }

    private class FloorToggleButton extends JButton {
        private final String text;
        private boolean active;

        FloorToggleButton(String text) {
            this.text = text;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setPreferredSize(new Dimension(s(120), s(46)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setActive(boolean a) {
            active = a;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            int rad = s(12);
            RoundRectangle2D r = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, rad, rad);
            g.setColor(active ? BRAND_BLUE : SURFACE_SUBTLE);
            g.fill(r);
            g.setColor(active ? BRAND_BLUE : BORDER);
            g.draw(r);

            g.setFont(uiFont(Font.BOLD, 14));
            g.setColor(active ? Color.WHITE : TEXT_SECONDARY);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, (getWidth() - fm.stringWidth(text)) / 2,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    private class DestinationTile extends JButton {
        private final Destination dest;
        private final boolean selected;
        private final boolean here;

        DestinationTile(Destination dest, boolean selected, boolean here) {
            this.dest = dest;
            this.selected = selected;
            this.here = here;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            int w = getWidth(), h = getHeight();
            int rad = s(18);
            RoundRectangle2D r = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, rad, rad);

            Color fill = here ? HEALTH_GREEN_SOFT : selected ? BRAND_BLUE_SOFT : SURFACE;
            Color stroke = here ? HEALTH_GREEN : selected ? BRAND_BLUE : BORDER;
            g.setColor(fill);
            g.fill(r);
            g.setColor(stroke);
            g.draw(r);

            String badge = stopAlert.isVisible() ? "Locked" : here ? "Here" : selected ? "Selected" : "Go";
            Color badgeColor = here ? HEALTH_GREEN_TEXT : selected ? BRAND_BLUE : TEXT_MUTED;
            g.setFont(uiFont(Font.BOLD, 12));
            g.setColor(badgeColor);
            FontMetrics bm = g.getFontMetrics();
            g.drawString(badge, w - s(16) - bm.stringWidth(badge), s(24));

            // Large centered placeholder / photo area with generous whitespace margins
            int padX = s(24);
            int topY = s(34);
            int bottomReserved = s(56);
            int maxBoxH = Math.max(s(44), h - topY - bottomReserved);
            int boxW = Math.max(s(64), w - padX * 2);
            int boxH = Math.min(maxBoxH, (int) Math.round(boxW * 0.68));
            int boxX = (w - boxW) / 2;
            int boxY = topY + (maxBoxH - boxH) / 2;
            int imgRad = s(14);

            Shape oldClip = g.getClip();
            RoundRectangle2D imgBox = new RoundRectangle2D.Double(boxX, boxY, boxW, boxH, imgRad, imgRad);
            Color boxFill = here ? new Color(209, 250, 229) : selected ? new Color(224, 231, 255) : SURFACE_SUBTLE;
            Color boxStroke = here ? HEALTH_GREEN : selected ? BRAND_BLUE : BORDER;
            g.setColor(boxFill);
            g.fill(imgBox);

            if (dest.image != null) {
                g.setClip(imgBox);
                int iw = dest.image.getWidth();
                int ih = dest.image.getHeight();
                double scale = Math.max((double) boxW / iw, (double) boxH / ih);
                int dw = (int) Math.round(iw * scale);
                int dh = (int) Math.round(ih * scale);
                int dx = boxX + (boxW - dw) / 2;
                int dy = boxY + (boxH - dh) / 2;
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(dest.image, dx, dy, dw, dh, null);
                g.setClip(oldClip);
            } else {
                drawPlaceholderIcon(g, dest.kind, boxX + boxW / 2.0, boxY + boxH / 2.0,
                        Math.min(boxW, boxH) * 0.42,
                        here ? HEALTH_GREEN_TEXT : BRAND_BLUE);
            }

            g.setColor(boxStroke);
            g.setStroke(new BasicStroke(sf(1.2f)));
            g.draw(imgBox);

            // Centered destination name with generous bottom whitespace and auto-fit font sizing
            int fontSize = 15;
            g.setFont(uiFont(Font.BOLD, fontSize));
            FontMetrics nm = g.getFontMetrics();
            int maxTextW = w - s(24);
            while (nm.stringWidth(dest.name) > maxTextW && fontSize > 12) {
                fontSize--;
                g.setFont(uiFont(Font.BOLD, fontSize));
                nm = g.getFontMetrics();
            }
            g.setColor(TEXT_PRIMARY);
            g.drawString(dest.name, (w - nm.stringWidth(dest.name)) / 2, h - s(22));
            g.dispose();
        }

        private void drawPlaceholderIcon(Graphics2D g, String kind, double cx, double cy, double sz, Color color) {
            double r = sz / 2.0;
            g.setColor(color);
            g.setStroke(new BasicStroke(sf(2.4f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            switch (kind) {
                case "elevator": {
                    g.draw(new RoundRectangle2D.Double(cx - r * 0.85, cy - r * 0.85, r * 1.7, r * 1.7, r * 0.35, r * 0.35));
                    double lx = cx - r * 0.32;
                    g.draw(new Line2D.Double(lx, cy + r * 0.38, lx, cy - r * 0.38));
                    g.draw(new Line2D.Double(lx - r * 0.22, cy - r * 0.14, lx, cy - r * 0.38));
                    g.draw(new Line2D.Double(lx + r * 0.22, cy - r * 0.14, lx, cy - r * 0.38));
                    double rx = cx + r * 0.32;
                    g.draw(new Line2D.Double(rx, cy - r * 0.38, rx, cy + r * 0.38));
                    g.draw(new Line2D.Double(rx - r * 0.22, cy + r * 0.14, rx, cy + r * 0.38));
                    g.draw(new Line2D.Double(rx + r * 0.22, cy + r * 0.14, rx, cy + r * 0.38));
                    break;
                }
                case "bathroom": {
                    g.draw(new RoundRectangle2D.Double(cx - r * 0.85, cy - r * 0.85, r * 1.7, r * 1.7, r * 0.35, r * 0.35));
                    g.fill(new Ellipse2D.Double(cx - r * 0.18, cy - r * 0.56, r * 0.36, r * 0.36));
                    g.draw(new Line2D.Double(cx, cy - r * 0.14, cx, cy + r * 0.28));
                    g.draw(new Line2D.Double(cx - r * 0.32, cy + r * 0.05, cx + r * 0.32, cy + r * 0.05));
                    g.draw(new Line2D.Double(cx, cy + r * 0.28, cx - r * 0.24, cy + r * 0.58));
                    g.draw(new Line2D.Double(cx, cy + r * 0.28, cx + r * 0.24, cy + r * 0.58));
                    break;
                }
                case "lab": {
                    Path2D flask = new Path2D.Double();
                    flask.moveTo(cx - r * 0.25, cy - r * 0.72);
                    flask.lineTo(cx + r * 0.25, cy - r * 0.72);
                    flask.moveTo(cx - r * 0.18, cy - r * 0.72);
                    flask.lineTo(cx - r * 0.18, cy - r * 0.22);
                    flask.lineTo(cx - r * 0.72, cy + r * 0.65);
                    flask.lineTo(cx + r * 0.72, cy + r * 0.65);
                    flask.lineTo(cx + r * 0.18, cy - r * 0.22);
                    flask.lineTo(cx + r * 0.18, cy - r * 0.72);
                    g.draw(flask);
                    g.draw(new Line2D.Double(cx - r * 0.45, cy + r * 0.28, cx + r * 0.45, cy + r * 0.28));
                    break;
                }
                case "lecture": {
                    // Presentation / whiteboard screen
                    g.draw(new RoundRectangle2D.Double(cx - r * 0.85, cy - r * 0.68, r * 1.7, r * 1.1, r * 0.18, r * 0.18));
                    g.draw(new Line2D.Double(cx - r * 0.42, cy - r * 0.28, cx + r * 0.42, cy - r * 0.28));
                    g.draw(new Line2D.Double(cx - r * 0.42, cy + r * 0.04, cx + r * 0.22, cy + r * 0.04));
                    g.draw(new Line2D.Double(cx, cy + r * 0.42, cx - r * 0.35, cy + r * 0.78));
                    g.draw(new Line2D.Double(cx, cy + r * 0.42, cx + r * 0.35, cy + r * 0.78));
                    break;
                }
                case "common": {
                    // Shared lounge / seating area
                    g.draw(new RoundRectangle2D.Double(cx - r * 0.85, cy - r * 0.42, r * 1.7, r * 0.78, r * 0.24, r * 0.24));
                    g.draw(new Line2D.Double(cx - r * 0.62, cy + r * 0.36, cx - r * 0.62, cy + r * 0.64));
                    g.draw(new Line2D.Double(cx + r * 0.62, cy + r * 0.36, cx + r * 0.62, cy + r * 0.64));
                    g.draw(new Line2D.Double(cx - r * 0.42, cy - r * 0.12, cx + r * 0.42, cy - r * 0.12));
                    break;
                }
                case "desk": {
                    g.draw(new Ellipse2D.Double(cx - r * 0.80, cy - r * 0.80, r * 1.6, r * 1.6));
                    g.fill(new Ellipse2D.Double(cx - r * 0.08, cy - r * 0.45, r * 0.16, r * 0.16));
                    g.draw(new Line2D.Double(cx, cy - r * 0.12, cx, cy + r * 0.42));
                    break;
                }
                default: {
                    g.draw(new RoundRectangle2D.Double(cx - r * 0.55, cy - r * 0.82, r * 1.1, r * 1.64, r * 0.18, r * 0.18));
                    g.fill(new Ellipse2D.Double(cx + r * 0.22, cy - r * 0.06, r * 0.16, r * 0.16));
                    break;
                }
            }
        }
    }

    private class StopButton extends JButton {
        StopButton() {
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setPreferredSize(new Dimension(screenWidth - s(32), s(84)));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, s(84)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            int w = getWidth(), h = getHeight();
            int rad = s(18);
            RoundRectangle2D r = new RoundRectangle2D.Double(0, 0, w - 1, h - 1, rad, rad);
            g.setColor(getModel().isPressed() ? STOP_RED_HOVER : STOP_RED);
            g.fill(r);

            g.setFont(uiFont(Font.BOLD, 24));
            g.setColor(Color.WHITE);
            FontMetrics fm = g.getFontMetrics();
            g.drawString("STOP", (w - fm.stringWidth("STOP")) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    private class SecondaryButton extends JButton {
        private final String label;

        SecondaryButton(String label) {
            this.label = label;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setPreferredSize(new Dimension(s(176), s(44)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            int w = getWidth(), h = getHeight();
            int rad = s(12);
            RoundRectangle2D r = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, rad, rad);
            g.setColor(getModel().isPressed() ? new Color(219, 228, 255) : BRAND_BLUE_SOFT);
            g.fill(r);
            g.setColor(BRAND_BLUE);
            g.setStroke(new BasicStroke(sf(1.2f)));
            g.draw(r);

            g.setFont(uiFont(Font.BOLD, 14));
            FontMetrics fm = g.getFontMetrics();
            int iconW = s(14);
            int gap = s(8);
            int totalW = iconW + gap + fm.stringWidth(label);
            int startX = (w - totalW) / 2;

            // Small upload tray icon centered alongside text
            double ix = startX + iconW / 2.0;
            double iy = h / 2.0;
            g.setStroke(new BasicStroke(sf(1.8f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(ix, iy + s(2), ix, iy - s(6)));
            g.draw(new Line2D.Double(ix - s(4), iy - s(2), ix, iy - s(6)));
            g.draw(new Line2D.Double(ix + s(4), iy - s(2), ix, iy - s(6)));
            Path2D tray = new Path2D.Double();
            tray.moveTo(ix - s(6), iy + s(2));
            tray.lineTo(ix - s(6), iy + s(6));
            tray.lineTo(ix + s(6), iy + s(6));
            tray.lineTo(ix + s(6), iy + s(2));
            g.draw(tray);

            g.drawString(label, startX + iconW + gap, (h - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    private class PrimaryButton extends JButton {
        private final String label;

        PrimaryButton(String label) {
            this.label = label;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setPreferredSize(new Dimension(s(144), s(44)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            int rad = s(12);
            RoundRectangle2D r = new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), rad, rad);
            g.setColor(BRAND_BLUE);
            g.fill(r);
            g.setFont(uiFont(Font.BOLD, 14));
            g.setColor(Color.WHITE);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(label, (getWidth() - fm.stringWidth(label)) / 2,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    private class RingGaugeView extends JComponent {
        private double soc;
        private final int size;

        RingGaugeView(double soc, int size) {
            this.soc = soc;
            this.size = size;
            Dimension d = new Dimension(size, size);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
        }

        void setSoc(double soc) {
            this.soc = soc;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            double pad = s(4);
            double d = size - pad * 2;
            g.setStroke(new BasicStroke(sf(5f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(BORDER);
            g.draw(new Arc2D.Double(pad, pad, d, d, 0, 360, Arc2D.OPEN));
            if (soc >= 0.0 && soc <= 1.0) {
                g.setColor(HEALTH_GREEN);
                g.draw(new Arc2D.Double(pad, pad, d, d, 90, -360 * soc, Arc2D.OPEN));
            }
            g.dispose();
        }
    }

    private class BoltBadgeView extends JComponent {
        BoltBadgeView() {
            Dimension d = new Dimension(s(40), s(40));
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            g.scale(uiScale, uiScale);
            g.setColor(BRAND_BLUE_SOFT);
            g.fill(new RoundRectangle2D.Double(0, 0, 40, 40, 12, 12));
            g.setColor(BRAND_BLUE);
            Path2D bolt = new Path2D.Double();
            bolt.moveTo(22, 10);
            bolt.lineTo(14, 21);
            bolt.lineTo(20, 21);
            bolt.lineTo(18, 30);
            bolt.lineTo(26, 19);
            bolt.lineTo(20, 19);
            bolt.closePath();
            g.fill(bolt);
            g.dispose();
        }
    }

    private class MapGraphicView extends JComponent {
        MapGraphicView() {
            Dimension d = new Dimension(s(104), s(70));
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = smooth(g0);
            g.scale(uiScale, uiScale);
            Path2D map = new Path2D.Double();
            map.moveTo(6, 16);
            map.lineTo(32, 8);
            map.lineTo(58, 18);
            map.lineTo(84, 10);
            map.lineTo(84, 54);
            map.lineTo(58, 62);
            map.lineTo(32, 52);
            map.lineTo(6, 60);
            map.closePath();
            g.setColor(BRAND_BLUE_SOFT);
            g.fill(map);
            g.setColor(BRAND_BLUE);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(map);

            double px = 72, py = 34;
            Path2D pin = new Path2D.Double();
            pin.moveTo(px, py);
            pin.curveTo(px - 7, py - 8, px - 7, py - 18, px, py - 18);
            pin.curveTo(px + 7, py - 18, px + 7, py - 8, px, py);
            g.fill(pin);
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(px - 2.5, py - 14.5, 5, 5));
            g.dispose();
        }
    }
}
