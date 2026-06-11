package com.qqrobot.launcher;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class QqRobotLauncher {

    private static final Color BACKGROUND = new Color(246, 248, 251);
    private static final Color CARD = Color.WHITE;
    private static final Color ACCENT = new Color(42, 114, 173);
    private static final Color ACCENT_DARK = new Color(29, 68, 105);
    private static final Color TEXT = new Color(31, 41, 55);
    private static final Color MUTED = new Color(107, 114, 128);
    private static final Color OK = new Color(28, 142, 94);
    private static final Color WARN = new Color(193, 120, 23);
    private static final Color ERROR = new Color(196, 57, 57);
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Pattern ANSI_PATTERN = Pattern.compile("\u001B\\[[0-9;]*[A-Za-z]");
    private static final Pattern NAPCAT_WEB_UI_PATTERN = Pattern.compile("WebUi User Panel Url:\\s*(https?://\\S+)");
    private static final int MIN_BACKEND_JAVA_MAJOR = 17;

    private final Path dataHome;
    private final Path configDir;
    private final Path botConfigDir;
    private final Path logDir;
    private final Path settingsFile;
    private final Path backendJar;
    private final Path bundledNapCatZip;
    private final ScheduledExecutorService healthExecutor;

    private JFrame frame;
    private JTextField napcatPathField;
    private JTextField botQqField;
    private JTextField sourceGroupField;
    private JTextField serviceGroupField;
    private JTextField targetBotQqField;
    private JTextField dbHostField;
    private JTextField dbPortField;
    private JTextField dbNameField;
    private JTextField dbUserField;
    private JPasswordField dbPasswordField;
    private JTextField napcatApiPortField;
    private JTextField napcatEventPortField;
    private JPasswordField onebotApiTokenField;
    private JTextField backendPortField;
    private JTextField napcatWebUiField;
    private JLabel napcatStatusLabel;
    private JLabel napcatApiStatusLabel;
    private JLabel backendStatusLabel;
    private JLabel backendPortStatusLabel;
    private JTextArea logArea;
    private JButton saveButton;
    private JButton startButton;
    private JButton stopButton;

    private volatile Process napcatProcess;
    private volatile Process backendProcess;
    private SwingWorker<Void, String> startWorker;
    private ScheduledFuture<?> statusTask;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Keep default Swing look and feel when the system theme is unavailable.
            }
            new QqRobotLauncher().showWindow();
        });
    }

    public QqRobotLauncher() {
        this.dataHome = resolveDataHome();
        this.configDir = dataHome.resolve("config");
        this.botConfigDir = configDir.resolve("simbot-bots");
        this.logDir = dataHome.resolve("logs");
        this.settingsFile = configDir.resolve("launcher.properties");
        this.backendJar = resolveBackendJar();
        this.bundledNapCatZip = resolveBundledNapCatZip();
        this.healthExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "runtime-health-monitor");
            thread.setDaemon(true);
            return thread;
        });
    }

    private void showWindow() {
        Settings settings = loadSettings();
        frame = new JFrame("QQ麻将战绩机器人");
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(820, 560));
        frame.setContentPane(createContent(settings));
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                stopStatusMonitor();
            }
        });
        frame.setSize(new Dimension(1080, 760));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        appendLog("启动器已打开，配置目录: " + configDir);
        appendLog("后端 jar: " + backendJar);
        if (Files.isRegularFile(bundledNapCatZip)) {
            appendLog("检测到内置 NapCat 安装包: " + bundledNapCatZip);
        }
        startStatusMonitor();
    }

    private JPanel createContent(Settings settings) {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(BACKGROUND);
        root.add(createHeader(), BorderLayout.NORTH);

        JPanel main = new JPanel(new BorderLayout(0, 0));
        main.setBorder(new EmptyBorder(18, 22, 18, 22));
        main.setOpaque(false);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 12, 12);
        form.add(createNapCatCard(settings), gbc);
        gbc.gridx = 1;
        gbc.insets = new Insets(0, 12, 12, 0);
        form.add(createBusinessCard(settings), gbc);
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = new Insets(12, 0, 0, 12);
        form.add(createDatabaseCard(settings), gbc);

        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setBorder(BorderFactory.createEmptyBorder());
        formScroll.getViewport().setBackground(BACKGROUND);
        formScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        formScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);

        JPanel monitor = new JPanel(new BorderLayout(0, 12));
        monitor.setOpaque(false);
        monitor.add(createRuntimeCard(settings), BorderLayout.NORTH);
        monitor.add(createLogPanel(), BorderLayout.CENTER);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 14));
        tabs.addTab("配置", formScroll);
        tabs.addTab("运行监控", monitor);
        main.add(tabs, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        root.add(createActionBar(), BorderLayout.SOUTH);
        return root;
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 4));
        header.setBackground(ACCENT_DARK);
        header.setBorder(new EmptyBorder(22, 28, 22, 28));

        JLabel title = new JLabel("QQ麻将战绩机器人");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 26));

        JLabel subtitle = new JLabel("配置 NapCat、QQ 账号、群号和数据库，一键启动机器人服务");
        subtitle.setForeground(new Color(213, 225, 237));
        subtitle.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));

        JPanel textPanel = new JPanel(new BorderLayout(0, 5));
        textPanel.setOpaque(false);
        textPanel.add(title, BorderLayout.NORTH);
        textPanel.add(subtitle, BorderLayout.SOUTH);

        header.add(textPanel, BorderLayout.WEST);
        return header;
    }

    private JPanel createNapCatCard(Settings settings) {
        JPanel card = card("NapCat 位置与账号");

        napcatPathField = textField(settings.napcatPath);
        JButton browseButton = secondaryButton("选择目录");
        browseButton.addActionListener(event -> browseNapCatDirectory());
        addFieldWithButton(card, 0, "NapCat Shell 目录", napcatPathField, browseButton);

        botQqField = textField(settings.botQq);
        addField(card, 1, "机器人 QQ", botQqField);

        napcatApiPortField = textField(String.valueOf(settings.napcatApiPort));
        napcatEventPortField = textField(String.valueOf(settings.napcatEventPort));
        addField(card, 2, "HTTP 端口", napcatApiPortField);
        addField(card, 3, "WS 端口", napcatEventPortField);

        onebotApiTokenField = new JPasswordField(settings.onebotApiToken);
        styleTextField(onebotApiTokenField);
        addField(card, 4, "HTTP Token", onebotApiTokenField);

        return card;
    }

    private JPanel createBusinessCard(Settings settings) {
        JPanel card = card("群与业务配置");

        sourceGroupField = textField(settings.sourceGroupId);
        serviceGroupField = textField(settings.serviceGroupId);
        addField(card, 0, "数据源群号", sourceGroupField);
        addField(card, 1, "服务群号", serviceGroupField);

        targetBotQqField = textField(settings.targetBotQq);
        addField(card, 2, "数据播报 Bot QQ", targetBotQqField);

        return card;
    }

    private JPanel createDatabaseCard(Settings settings) {
        JPanel card = card("数据库连接");

        dbHostField = textField(settings.dbHost);
        dbPortField = textField(String.valueOf(settings.dbPort));
        addField(card, 0, "MySQL 地址", dbHostField);
        addField(card, 1, "MySQL 端口", dbPortField);

        dbNameField = textField(settings.dbName);
        dbUserField = textField(settings.dbUser);
        addField(card, 2, "数据库名", dbNameField);
        addField(card, 3, "用户名", dbUserField);

        dbPasswordField = new JPasswordField(settings.dbPassword);
        styleTextField(dbPasswordField);
        addField(card, 4, "密码", dbPasswordField);

        return card;
    }

    private JPanel createRuntimeCard(Settings settings) {
        JPanel card = card("运行状态");

        backendPortField = textField(String.valueOf(settings.backendPort));
        addField(card, 0, "后端端口", backendPortField);

        napcatWebUiField = textField("");
        napcatWebUiField.setEditable(false);
        JButton openWebUiButton = secondaryButton("打开");
        openWebUiButton.addActionListener(event -> openNapCatWebUi());
        addFieldWithButton(card, 1, "NapCat WebUI", napcatWebUiField, openWebUiButton);

        napcatStatusLabel = statusLabel("NapCat WS: 未检测");
        napcatApiStatusLabel = statusLabel("NapCat HTTP: 未检测");
        backendStatusLabel = statusLabel("后端进程: 未检测");
        backendPortStatusLabel = statusLabel("后端端口: 未检测");
        addStatus(card, 2, napcatStatusLabel, napcatApiStatusLabel);
        addStatus(card, 3, backendStatusLabel, backendPortStatusLabel);

        JLabel pathLabel = new JLabel("运行数据: " + dataHome);
        pathLabel.setForeground(MUTED);
        pathLabel.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 12));
        GridBagConstraints gbc = baseGbc();
        gbc.gridy = 5;
        gbc.gridwidth = 4;
        gbc.insets = new Insets(10, 6, 0, 6);
        card.add(pathLabel, gbc);

        return card;
    }

    private JPanel createLogPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setOpaque(false);
        JLabel label = new JLabel("启动日志");
        label.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 14));
        label.setForeground(TEXT);

        logArea = new JTextArea(12, 80);
        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setFont(resolveLogFont());
        logArea.setForeground(new Color(45, 55, 72));
        logArea.setBackground(new Color(251, 252, 254));
        logArea.setBorder(new EmptyBorder(8, 8, 8, 8));

        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setBorder(BorderFactory.createLineBorder(new Color(220, 226, 235)));

        panel.add(label, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.setMinimumSize(new Dimension(320, 180));
        return panel;
    }

    private JPanel createActionBar() {
        JPanel actions = new JPanel(new BorderLayout());
        actions.setBackground(Color.WHITE);
        actions.setBorder(new EmptyBorder(14, 22, 14, 22));

        JPanel left = new JPanel();
        left.setOpaque(false);
        JButton logsButton = secondaryButton("打开日志目录");
        logsButton.addActionListener(event -> openLogDirectory());
        JButton uninstallButton = dangerButton("卸载");
        uninstallButton.addActionListener(event -> uninstallApplication());
        left.add(logsButton);
        left.add(uninstallButton);

        JPanel right = new JPanel();
        right.setOpaque(false);
        saveButton = secondaryButton("保存配置");
        startButton = primaryButton("一键启动");
        stopButton = dangerButton("停止");
        saveButton.addActionListener(event -> saveOnly());
        startButton.addActionListener(event -> startAll());
        stopButton.addActionListener(event -> stopAll());
        right.add(saveButton);
        right.add(stopButton);
        right.add(startButton);

        actions.add(left, BorderLayout.WEST);
        actions.add(right, BorderLayout.EAST);
        return actions;
    }

    private JPanel card(String title) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(224, 229, 237)),
                new EmptyBorder(18, 18, 18, 18)
        ));

        JLabel label = new JLabel(title);
        label.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 16));
        label.setForeground(TEXT);
        GridBagConstraints gbc = baseGbc();
        gbc.gridy = 0;
        gbc.gridwidth = 4;
        gbc.insets = new Insets(0, 2, 14, 2);
        panel.add(label, gbc);
        return panel;
    }

    private void addField(JPanel panel, int row, String label, JTextField field) {
        addLabel(panel, row, 0, label);
        GridBagConstraints gbc = baseGbc();
        gbc.gridx = 1;
        gbc.gridy = row + 1;
        gbc.gridwidth = 3;
        gbc.weightx = 1;
        panel.add(field, gbc);
    }

    private void addFieldWithButton(JPanel panel, int row, String label, JTextField field, JButton button) {
        addLabel(panel, row, 0, label);
        GridBagConstraints fieldGbc = baseGbc();
        fieldGbc.gridx = 1;
        fieldGbc.gridy = row + 1;
        fieldGbc.gridwidth = 2;
        fieldGbc.weightx = 1;
        panel.add(field, fieldGbc);

        GridBagConstraints buttonGbc = baseGbc();
        buttonGbc.gridx = 3;
        buttonGbc.gridy = row + 1;
        buttonGbc.weightx = 0;
        panel.add(button, buttonGbc);
    }

    private void addTwoFields(JPanel panel, int row, String leftLabel, JTextField leftField,
                              String rightLabel, JTextField rightField) {
        addLabel(panel, row, 0, leftLabel);
        GridBagConstraints leftGbc = baseGbc();
        leftGbc.gridx = 1;
        leftGbc.gridy = row + 1;
        leftGbc.weightx = 1;
        panel.add(leftField, leftGbc);

        addLabel(panel, row, 2, rightLabel);
        GridBagConstraints rightGbc = baseGbc();
        rightGbc.gridx = 3;
        rightGbc.gridy = row + 1;
        rightGbc.weightx = 1;
        panel.add(rightField, rightGbc);
    }

    private void addStatus(JPanel panel, int row, JLabel leftStatus, JLabel rightStatus) {
        GridBagConstraints leftGbc = baseGbc();
        leftGbc.gridx = 0;
        leftGbc.gridy = row + 1;
        leftGbc.gridwidth = 2;
        leftGbc.weightx = 1;
        panel.add(leftStatus, leftGbc);

        GridBagConstraints rightGbc = baseGbc();
        rightGbc.gridx = 2;
        rightGbc.gridy = row + 1;
        rightGbc.gridwidth = 2;
        rightGbc.weightx = 1;
        panel.add(rightStatus, rightGbc);
    }

    private void addLabel(JPanel panel, int row, int column, String text) {
        JLabel label = new JLabel(text);
        label.setForeground(MUTED);
        label.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 13));
        label.setHorizontalAlignment(SwingConstants.RIGHT);
        GridBagConstraints gbc = baseGbc();
        gbc.gridx = column;
        gbc.gridy = row + 1;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        panel.add(label, gbc);
    }

    private GridBagConstraints baseGbc() {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.CENTER;
        return gbc;
    }

    private JTextField textField(String value) {
        JTextField field = new JTextField(value);
        styleTextField(field);
        return field;
    }

    private void styleTextField(JTextField field) {
        field.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        field.setForeground(TEXT);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(203, 213, 225)),
                new EmptyBorder(8, 10, 8, 10)
        ));
    }

    private JLabel statusLabel(String text) {
        JLabel label = new JLabel(text);
        label.setOpaque(true);
        label.setBackground(new Color(243, 246, 249));
        label.setForeground(MUTED);
        label.setBorder(new EmptyBorder(9, 12, 9, 12));
        label.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 13));
        return label;
    }

    private JButton primaryButton(String text) {
        JButton button = baseButton(text);
        button.setBackground(ACCENT);
        button.setForeground(Color.WHITE);
        return button;
    }

    private JButton secondaryButton(String text) {
        JButton button = baseButton(text);
        button.setBackground(new Color(238, 243, 248));
        button.setForeground(ACCENT_DARK);
        return button;
    }

    private JButton dangerButton(String text) {
        JButton button = baseButton(text);
        button.setBackground(new Color(250, 236, 236));
        button.setForeground(ERROR);
        return button;
    }

    private JButton baseButton(String text) {
        JButton button = new JButton(text);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(9, 16, 9, 16));
        button.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 13));
        return button;
    }

    private Font resolveLogFont() {
        String[] candidates = {"Microsoft YaHei UI", "Microsoft YaHei", "SimSun", "DialogInput"};
        for (String candidate : candidates) {
            Font font = new Font(candidate, Font.PLAIN, 13);
            if (font.canDisplay('启') && font.canDisplay('动')) {
                return font;
            }
        }
        return new Font(Font.MONOSPACED, Font.PLAIN, 13);
    }

    private Settings loadSettings() {
        Settings settings = new Settings();
        settings.napcatPath = defaultNapCatPath();
        if (!Files.exists(settingsFile)) {
            return settings;
        }

        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(settingsFile, StandardCharsets.UTF_8)) {
            properties.load(reader);
            settings.napcatPath = properties.getProperty("napcat.path", settings.napcatPath);
            settings.botQq = properties.getProperty("bot.qq", settings.botQq);
            settings.sourceGroupId = properties.getProperty("source.group.id", settings.sourceGroupId);
            settings.serviceGroupId = properties.getProperty("service.group.id", settings.serviceGroupId);
            settings.targetBotQq = properties.getProperty("target.bot.qq", settings.targetBotQq);
            settings.dbHost = properties.getProperty("db.host", settings.dbHost);
            settings.dbPort = parseInt(properties.getProperty("db.port"), settings.dbPort, false);
            settings.dbName = properties.getProperty("db.name", settings.dbName);
            settings.dbUser = properties.getProperty("db.user", settings.dbUser);
            settings.dbPassword = properties.getProperty("db.password", settings.dbPassword);
            settings.napcatApiPort = parseInt(properties.getProperty("napcat.api.port"), settings.napcatApiPort, false);
            settings.napcatEventPort = parseInt(properties.getProperty("napcat.event.port"), settings.napcatEventPort, false);
            settings.onebotApiToken = properties.getProperty("onebot.api.token", settings.onebotApiToken);
            settings.backendPort = parseInt(properties.getProperty("backend.port"), settings.backendPort, true);
        } catch (Exception e) {
            showError("读取配置失败，将使用默认配置。", e);
        }
        return settings;
    }

    private void browseNapCatDirectory() {
        JFileChooser chooser = new JFileChooser(napcatPathField.getText().trim());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("选择 NapCat Shell 目录");
        int result = chooser.showOpenDialog(frame);
        if (result == JFileChooser.APPROVE_OPTION) {
            napcatPathField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void saveOnly() {
        try {
            Settings settings = collectSettings(false);
            writeRuntimeConfig(settings);
            writeLauncherSettings(settings);
            appendLog("配置已保存。");
        } catch (Exception e) {
            showError("保存配置失败。", e);
        }
    }

    private void startAll() {
        if (startWorker != null && !startWorker.isDone()) {
            appendLog("启动流程正在执行，请稍等。");
            return;
        }

        Settings settings;
        try {
            settings = collectSettings(true);
            writeRuntimeConfig(settings);
            writeLauncherSettings(settings);
        } catch (Exception e) {
            showError("启动前配置检查失败。", e);
            return;
        }

        setBusy(true);
        startWorker = new SwingWorker<Void, String>() {
            @Override
            protected Void doInBackground() throws Exception {
                LogSink sink = this::publish;
                try {
                    startNapCat(settings, sink);
                    ensureStartNotCancelled();
                    startBackend(settings, sink);
                } catch (Exception e) {
                    sink.log("启动失败，正在自动清理已启动的进程。");
                    stopProcess(backendProcess, "后端服务", sink);
                    backendProcess = null;
                    stopNapCatProcesses(sink);
                    stopProcess(napcatProcess, "NapCat", sink);
                    napcatProcess = null;
                    throw e;
                }
                return null;
            }

            @Override
            protected void process(List<String> chunks) {
                for (String chunk : chunks) {
                    appendLog(chunk);
                }
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    get();
                    appendLog("一键启动流程完成。");
                } catch (Exception e) {
                    showError("启动失败。", e);
                } finally {
                    updateRuntimeStatus();
                }
            }
        };
        startWorker.execute();
    }

    private void stopAll() {
        setBusy(true);
        if (startWorker != null && !startWorker.isDone()) {
            startWorker.cancel(true);
        }
        SwingWorker<Void, String> worker = new SwingWorker<Void, String>() {
            @Override
            protected Void doInBackground() {
                LogSink sink = this::publish;
                stopProcess(backendProcess, "后端服务", sink);
                backendProcess = null;
                stopBackendProcesses(sink);
                stopNapCatProcesses(sink);
                stopProcess(napcatProcess, "NapCat", sink);
                napcatProcess = null;
                return null;
            }

            @Override
            protected void process(List<String> chunks) {
                for (String chunk : chunks) {
                    appendLog(chunk);
                }
            }

            @Override
            protected void done() {
                setBusy(false);
                updateRuntimeStatus();
            }
        };
        worker.execute();
    }

    private void startNapCat(Settings settings, LogSink sink) throws IOException, InterruptedException {
        ensureStartNotCancelled();
        if (portOpen(settings.napcatEventPort, 1000)) {
            sink.log("NapCat WS 端口已可用，跳过 NapCat 启动。");
            return;
        }

        NapCatPaths paths = prepareNapCatPaths(settings, sink);
        Files.createDirectories(logDir);
        writeNapCatLoadScript(paths);

        Path logFile = logDir.resolve("napcat.log");
        sink.log("NapCat Shell: " + paths.shell);
        sink.log("NapCat App: " + paths.app);
        sink.log("NapCat Launcher: " + paths.launcher);
        sink.log("NapCat QQ.exe: " + paths.qq);
        sink.log("NapCat 机器人 QQ: " + settings.botQq);
        ProcessBuilder builder = new ProcessBuilder(
                "cmd.exe",
                "/c",
                "chcp 65001 >nul && \"" + paths.launcher + "\" \"" + paths.qq + "\" \"" + paths.hook + "\" " + settings.botQq
        );
        builder.directory(paths.shell.toFile());
        builder.redirectErrorStream(true);
        builder.environment().put("NAPCAT_PATCH_PACKAGE", paths.patchPackage.toString());
        builder.environment().put("NAPCAT_LOAD_PATH", paths.loadScript.toString());
        builder.environment().put("NAPCAT_INJECT_PATH", paths.hook.toString());
        builder.environment().put("NAPCAT_LAUNCHER_PATH", paths.launcher.toString());
        builder.environment().put("NAPCAT_MAIN_PATH", paths.main.toString());

        sink.log("正在启动 NapCat，日志: " + logFile);
        napcatProcess = builder.start();
        pumpProcessOutput(napcatProcess, "NapCat", logFile);
        waitForPort("NapCat WS", settings.napcatEventPort, 120, sink);
    }

    private void startBackend(Settings settings, LogSink sink) throws IOException, InterruptedException {
        ensureStartNotCancelled();
        if (backendProcess != null && backendProcess.isAlive()) {
            sink.log("后端服务已在本启动器中运行，跳过。");
            return;
        }
        if (settings.backendPort > 0 && portOpen(settings.backendPort, 1000)) {
            sink.log("后端端口已可用，跳过后端启动。");
            return;
        }
        if (!Files.exists(backendJar)) {
            throw new IOException("未找到后端 jar: " + backendJar);
        }

        Files.createDirectories(logDir);
        Path logFile = logDir.resolve("backend.log");
        String javaExe = resolveJavaExecutable();
        ProcessBuilder builder = new ProcessBuilder(
                javaExe,
                "-Dfile.encoding=UTF-8",
                "-Dqqrobot.runtime.dir=" + dataHome,
                "-jar",
                backendJar.toString(),
                "--spring.config.additional-location=" + configDir.toUri()
        );
        builder.directory(dataHome.toFile());
        builder.redirectErrorStream(true);

        sink.log("使用 Java 运行后端: " + javaExe);
        sink.log("正在启动 Java 后端，日志: " + logFile);
        backendProcess = builder.start();
        pumpProcessOutput(backendProcess, "后端", logFile);
        if (settings.backendPort > 0) {
            waitForPort("Java 后端", settings.backendPort, 45, sink);
        } else {
            TimeUnit.SECONDS.sleep(3);
            if (!backendProcess.isAlive()) {
                throw new IOException("Java 后端启动后立即退出，请查看日志: " + logFile);
            }
            sink.log("Java 后端已启动，端口为 0 时由 Spring Boot 自动分配。");
        }
    }

    private void stopProcess(Process process, String name, LogSink sink) {
        if (process == null) {
            sink.log(name + " 未由当前启动器启动，跳过。");
            return;
        }
        if (!process.isAlive()) {
            sink.log(name + " 已退出。");
            return;
        }

        try {
            process.destroy();
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
            sink.log(name + " 已发送停止信号。");
        } catch (Exception e) {
            sink.log(name + " 停止失败: " + e.getMessage());
        }
    }

    private void stopNapCatProcesses(LogSink sink) {
        String configuredPath = napcatPathField == null ? "" : napcatPathField.getText().trim();
        if (configuredPath.isEmpty()) {
            sink.log("NapCat 路径为空，无法按路径清理 NapCat 进程。");
            return;
        }

        try {
            Path shell = resolveNapCatShell(Paths.get(configuredPath).toAbsolutePath().normalize());
            stopProcessesUnderPath(shell, "NapCat/QQ", sink);
        } catch (Exception e) {
            sink.log("按路径清理 NapCat 进程失败: " + e.getMessage());
        }
    }

    private void stopBackendProcesses(LogSink sink) {
        try {
            stopProcessesByCommandLine(backendJar.toString(), "后端服务", sink);
        } catch (Exception e) {
            sink.log("按命令行清理后端进程失败: " + e.getMessage());
        }
    }

    private void stopProcessesUnderPath(Path root, String name, LogSink sink) throws IOException, InterruptedException {
        String script = ""
                + "$root = " + psQuoted(root.toString()) + "; "
                + "$root = [System.IO.Path]::GetFullPath($root).TrimEnd('\\'); "
                + "$items = Get-CimInstance Win32_Process | Where-Object { "
                + "  $_.ExecutablePath -and [System.IO.Path]::GetFullPath($_.ExecutablePath).StartsWith($root, [System.StringComparison]::OrdinalIgnoreCase) "
                + "}; "
                + "$count = 0; "
                + "$items | ForEach-Object { $count++; Invoke-CimMethod -InputObject $_ -MethodName Terminate | Out-Null }; "
                + "Write-Output $count";
        String output = runPowerShell(script).trim();
        sink.log(name + " 路径清理完成，结束进程数: " + (output.isEmpty() ? "0" : output));
    }

    private void stopProcessesByCommandLine(String keyword, String name, LogSink sink) throws IOException, InterruptedException {
        String script = ""
                + "$keyword = " + psQuoted(keyword) + "; "
                + "$items = Get-CimInstance Win32_Process | Where-Object { "
                + "  $_.CommandLine -and $_.CommandLine.IndexOf($keyword, [System.StringComparison]::OrdinalIgnoreCase) -ge 0 "
                + "}; "
                + "$count = 0; "
                + "$items | ForEach-Object { $count++; Invoke-CimMethod -InputObject $_ -MethodName Terminate | Out-Null }; "
                + "Write-Output $count";
        String output = runPowerShell(script).trim();
        sink.log(name + " 命令行清理完成，结束进程数: " + (output.isEmpty() ? "0" : output));
    }

    private String runPowerShell(String script) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-ExecutionPolicy",
                "Bypass",
                "-Command",
                script
        ).redirectErrorStream(true).start();

        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append(System.lineSeparator());
            }
        }

        if (!process.waitFor(12, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("PowerShell 清理进程超时。");
        }
        if (process.exitValue() != 0) {
            throw new IOException(output.toString().trim());
        }
        return output.toString();
    }

    private String psQuoted(String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private Settings collectSettings(boolean requireRuntimeFiles) throws IOException {
        Settings settings = new Settings();
        settings.napcatPath = napcatPathField.getText().trim();
        if (settings.napcatPath.isEmpty()) {
            settings.napcatPath = defaultNapCatPath();
            napcatPathField.setText(settings.napcatPath);
        }
        settings.botQq = requireDigits(botQqField, "机器人 QQ");
        settings.sourceGroupId = requireDigits(sourceGroupField, "数据源群号");
        settings.serviceGroupId = requireDigits(serviceGroupField, "服务群号");
        settings.targetBotQq = requireDigits(targetBotQqField, "数据播报 Bot QQ");
        settings.dbHost = requireText(dbHostField, "MySQL 地址");
        settings.dbPort = parsePort(dbPortField, "MySQL 端口", false);
        settings.dbName = requireText(dbNameField, "数据库名");
        settings.dbUser = requireText(dbUserField, "用户名");
        settings.dbPassword = new String(dbPasswordField.getPassword());
        settings.napcatApiPort = parsePort(napcatApiPortField, "HTTP 端口", false);
        settings.napcatEventPort = parsePort(napcatEventPortField, "WS 端口", false);
        settings.onebotApiToken = new String(onebotApiTokenField.getPassword()).trim();
        settings.backendPort = parsePort(backendPortField, "后端端口", true);

        if (requireRuntimeFiles) {
            prepareNapCatPaths(settings, message -> { });
            if (!Files.exists(backendJar)) {
                throw new IOException("未找到后端 jar: " + backendJar);
            }
        }
        return settings;
    }

    private void writeLauncherSettings(Settings settings) throws IOException {
        Files.createDirectories(configDir);
        Properties properties = new Properties();
        properties.setProperty("napcat.path", settings.napcatPath);
        properties.setProperty("bot.qq", settings.botQq);
        properties.setProperty("source.group.id", settings.sourceGroupId);
        properties.setProperty("service.group.id", settings.serviceGroupId);
        properties.setProperty("target.bot.qq", settings.targetBotQq);
        properties.setProperty("db.host", settings.dbHost);
        properties.setProperty("db.port", String.valueOf(settings.dbPort));
        properties.setProperty("db.name", settings.dbName);
        properties.setProperty("db.user", settings.dbUser);
        properties.setProperty("db.password", settings.dbPassword);
        properties.setProperty("napcat.api.port", String.valueOf(settings.napcatApiPort));
        properties.setProperty("napcat.event.port", String.valueOf(settings.napcatEventPort));
        properties.setProperty("onebot.api.token", settings.onebotApiToken);
        properties.setProperty("backend.port", String.valueOf(settings.backendPort));
        try (Writer writer = Files.newBufferedWriter(settingsFile, StandardCharsets.UTF_8)) {
            properties.store(writer, "QQ Robot launcher settings");
        }
    }

    private void writeRuntimeConfig(Settings settings) throws IOException {
        Files.createDirectories(configDir);
        Files.createDirectories(botConfigDir);
        Files.createDirectories(logDir);

        Path botConfigFile = botConfigDir.resolve("mybot.bot.json");
        Files.write(botConfigFile, buildBotJson(settings).getBytes(StandardCharsets.UTF_8));
        Files.write(configDir.resolve("application.yml"),
                buildApplicationYaml(settings, botConfigFile).getBytes(StandardCharsets.UTF_8));
    }

    private String buildApplicationYaml(Settings settings, Path botConfigFile) {
        String datasourceUrl = "jdbc:mysql://" + settings.dbHost + ":" + settings.dbPort + "/" + settings.dbName
                + "?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai";
        return ""
                + "spring:\n"
                + "  datasource:\n"
                + "    url: " + yamlQuoted(datasourceUrl) + "\n"
                + "    username: " + yamlQuoted(settings.dbUser) + "\n"
                + "    password: " + yamlQuoted(settings.dbPassword) + "\n"
                + "    driver-class-name: com.mysql.cj.jdbc.Driver\n"
                + "  sql:\n"
                + "    init:\n"
                + "      mode: always\n"
                + "      schema-locations: classpath:schema.sql\n"
                + "      continue-on-error: true\n"
                + "\n"
                + "server:\n"
                + "  port: " + settings.backendPort + "\n"
                + "\n"
                + "mybatis:\n"
                + "  mapper-locations: classpath:mybatis/*.xml\n"
                + "  type-aliases-package: com.qqrobot.model\n"
                + "  configuration:\n"
                + "    map-underscore-to-camel-case: true\n"
                + "    log-impl: org.apache.ibatis.logging.slf4j.Slf4jImpl\n"
                + "\n"
                + "logging:\n"
                + "  file:\n"
                + "    name: " + yamlQuoted(logDir.resolve("backend.log").toUri().toString()) + "\n"
                + "  level:\n"
                + "    com.qqrobot: INFO\n"
                + "\n"
                + "simbot:\n"
                + "  bots:\n"
                + "    configuration-json-resources:\n"
                + "      - " + yamlQuoted(botConfigFile.toUri().toString()) + "\n"
                + "\n"
                + "app:\n"
                + "  source-group-id: " + yamlQuoted(settings.sourceGroupId) + "\n"
                + "  service-group-id: " + yamlQuoted(settings.serviceGroupId) + "\n"
                + "  target-bot-qq: " + yamlQuoted(settings.targetBotQq) + "\n"
                + "  bot-qq: " + yamlQuoted(settings.botQq) + "\n"
                + "  onebot-api-server-host: " + yamlQuoted("http://127.0.0.1:" + settings.napcatApiPort) + "\n"
                + "  onebot-api-token: " + yamlQuoted(settings.onebotApiToken) + "\n"
                + "  report:\n"
                + "    enabled: true\n"
                + "    daily-cron: " + yamlQuoted("0 55 23 * * ?") + "\n"
                + "    weekly-cron: " + yamlQuoted("0 58 23 ? * SUN") + "\n";
    }

    private String buildBotJson(Settings settings) {
        return "{\n"
                + "  \"component\": \"simbot.onebot11\",\n"
                + "  \"authorization\": {\n"
                + "    \"botUniqueId\": " + jsonQuoted(settings.botQq) + ",\n"
                + "    \"apiServerHost\": " + jsonQuoted("http://127.0.0.1:" + settings.napcatApiPort) + ",\n"
                + "    \"eventServerHost\": " + jsonQuoted("ws://127.0.0.1:" + settings.napcatEventPort) + "\n"
                + "  },\n"
                + "  \"config\": {\n"
                + "    \"wsConnectMaxRetryTimes\": 2147483647,\n"
                + "    \"wsConnectRetryDelayMillis\": 3500\n"
                + "  }\n"
                + "}\n";
    }

    private NapCatPaths resolveNapCatPaths(Path selectedPath) throws IOException {
        Path shell = resolveNapCatShell(selectedPath.toAbsolutePath().normalize());
        Path app = resolveNapCatApp(shell);
        Path qq = shell.resolve("QQ.exe");
        Path launcher = app.resolve("NapCatWinBootMain.exe");
        Path hook = app.resolve("NapCatWinBootHook.dll");
        Path main = app.resolve("napcat.mjs");

        requireFile(qq, "QQ.exe");
        requireFile(launcher, "NapCatWinBootMain.exe");
        requireFile(hook, "NapCatWinBootHook.dll");
        requireFile(main, "napcat.mjs");

        return new NapCatPaths(
                shell,
                app,
                qq,
                launcher,
                hook,
                main,
                app.resolve("qqnt.json"),
                app.resolve("loadNapCat.js")
        );
    }

    private NapCatPaths prepareNapCatPaths(Settings settings, LogSink sink) throws IOException {
        Path selectedPath = Paths.get(settings.napcatPath).toAbsolutePath().normalize();
        try {
            return resolveNapCatPaths(selectedPath);
        } catch (IOException firstError) {
            if (!Files.isRegularFile(bundledNapCatZip)) {
                throw firstError;
            }
            sink.log("NapCat Shell 目录不存在，开始解压内置安装包。");
            extractBundledNapCat(selectedPath, sink);
            return resolveNapCatPaths(selectedPath);
        }
    }

    private void extractBundledNapCat(Path targetPath, LogSink sink) throws IOException {
        Path installRoot = targetPath;
        if (targetPath.getFileName() != null && targetPath.getFileName().toString().matches("NapCat\\.\\d+\\.Shell")) {
            installRoot = targetPath.getParent();
        }
        if (installRoot == null) {
            installRoot = dataHome.resolve("napcat");
        }
        Files.createDirectories(installRoot);

        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(bundledNapCatZip), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                Path output = installRoot.resolve(entry.getName()).normalize();
                if (!output.startsWith(installRoot)) {
                    throw new IOException("NapCat 压缩包包含非法路径: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(output);
                    continue;
                }
                if (output.getParent() != null) {
                    Files.createDirectories(output.getParent());
                }
                Files.copy(zip, output, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
        sink.log("内置 NapCat 已解压到: " + installRoot);
    }

    private Path resolveNapCatShell(Path selectedPath) throws IOException {
        if (Files.exists(selectedPath.resolve("QQ.exe"))) {
            return selectedPath;
        }

        if (Files.isDirectory(selectedPath)) {
            try (Stream<Path> children = Files.list(selectedPath)) {
                java.util.Optional<Path> directShell = children
                        .filter(Files::isDirectory)
                        .filter(path -> Files.exists(path.resolve("QQ.exe")))
                        .sorted(Comparator.comparing(path -> path.getFileName().toString(), Comparator.reverseOrder()))
                        .findFirst();
                if (directShell.isPresent()) {
                    return directShell.get();
                }
                return findNapCatShellRecursively(selectedPath)
                        .orElseThrow(() -> new IOException("所选目录下未找到 NapCat Shell 目录，请选择包含 QQ.exe 的目录。"));
            }
        }
        throw new IOException("NapCat 路径不存在: " + selectedPath);
    }

    private java.util.Optional<Path> findNapCatShellRecursively(Path selectedPath) {
        try (Stream<Path> paths = Files.walk(selectedPath, 4)) {
            return paths
                    .filter(Files::isDirectory)
                    .filter(path -> Files.exists(path.resolve("QQ.exe")))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString(), Comparator.reverseOrder()))
                    .findFirst();
        } catch (IOException e) {
            return java.util.Optional.empty();
        }
    }

    private Path resolveNapCatApp(Path shell) throws IOException {
        List<Path> candidates = new ArrayList<>();
        Path versions = shell.resolve("versions");
        if (Files.isDirectory(versions)) {
            try (Stream<Path> versionDirs = Files.list(versions)) {
                versionDirs
                        .filter(Files::isDirectory)
                        .map(path -> path.resolve("resources").resolve("app").resolve("napcat"))
                        .filter(Files::isDirectory)
                        .sorted(Comparator.comparing(path -> path.toString(), Comparator.reverseOrder()))
                        .forEach(candidates::add);
            }
        }
        candidates.add(shell.resolve("resources").resolve("app").resolve("napcat"));
        candidates.add(shell.resolve("napcat"));

        return candidates.stream()
                .filter(Files::isDirectory)
                .findFirst()
                .orElseThrow(() -> new IOException("未找到 NapCat app 目录，预期位置类似 versions\\版本号\\resources\\app\\napcat。"));
    }

    private void requireFile(Path file, String label) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new IOException("NapCat 文件缺失: " + label + " (" + file + ")");
        }
    }

    private void writeNapCatLoadScript(NapCatPaths paths) throws IOException {
        String normalized = paths.main.toAbsolutePath().normalize().toString().replace("\\", "/");
        String content = "(async () => { await import(\"file:///" + normalized + "\") })()\n";
        Files.write(paths.loadScript, content.getBytes(StandardCharsets.UTF_8));
    }

    private void waitForPort(String name, int port, int seconds, LogSink sink) throws InterruptedException, IOException {
        for (int i = 1; i <= seconds; i++) {
            ensureStartNotCancelled();
            if (portOpen(port, 1000)) {
                sink.log(name + " 已就绪，端口: " + port);
                return;
            }
            if (i % 5 == 0) {
                sink.log("等待 " + name + " 就绪中，已等待 " + i + " 秒。");
            }
            TimeUnit.SECONDS.sleep(1);
        }
        throw new IOException(name + " 在 " + seconds + " 秒内未就绪，端口: " + port);
    }

    private void ensureStartNotCancelled() throws InterruptedException {
        if (Thread.currentThread().isInterrupted() || (startWorker != null && startWorker.isCancelled())) {
            throw new InterruptedException("启动流程已取消。");
        }
    }

    private void pumpProcessOutput(Process process, String source, Path logFile) {
        Thread thread = new Thread(() -> {
            try {
                Files.createDirectories(logFile.getParent());
            } catch (IOException e) {
                appendLogFromAnyThread(source + " 日志目录创建失败: " + e.getMessage());
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
                 BufferedWriter writer = Files.newBufferedWriter(
                         logFile,
                         StandardCharsets.UTF_8,
                         StandardOpenOption.CREATE,
                         StandardOpenOption.APPEND)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String cleanLine = sanitizeProcessLine(line);
                    if ("NapCat".equals(source)) {
                        detectNapCatWebUiUrl(cleanLine);
                    }
                    String message = source + " | " + cleanLine;
                    appendLogFromAnyThread(message);
                    writer.write("[" + LOG_TIME.format(LocalDateTime.now()) + "] " + message);
                    writer.newLine();
                    writer.flush();
                }
            } catch (IOException e) {
                appendLogFromAnyThread(source + " 日志读取结束: " + e.getMessage());
            }
        }, source + "-log-reader");
        thread.setDaemon(true);
        thread.start();
    }

    private String sanitizeProcessLine(String line) {
        if (line == null) {
            return "";
        }
        return ANSI_PATTERN.matcher(line).replaceAll("").replace("\r", "").trim();
    }

    private void detectNapCatWebUiUrl(String line) {
        Matcher matcher = NAPCAT_WEB_UI_PATTERN.matcher(line);
        if (!matcher.find()) {
            return;
        }
        String url = normalizeNapCatWebUiUrl(matcher.group(1));
        SwingUtilities.invokeLater(() -> {
            String current = napcatWebUiField == null ? "" : napcatWebUiField.getText().trim();
            if (current.isEmpty() || !current.contains("127.0.0.1")) {
                napcatWebUiField.setText(url);
            }
            appendLog("已检测到 NapCat WebUI: " + url);
        });
    }

    private String normalizeNapCatWebUiUrl(String url) {
        String cleaned = url.replace("\r", "").trim();
        if (cleaned.startsWith("http://[::]:")) {
            return "http://127.0.0.1:" + cleaned.substring("http://[::]:".length());
        }
        if (cleaned.startsWith("https://[::]:")) {
            return "https://127.0.0.1:" + cleaned.substring("https://[::]:".length());
        }
        return cleaned;
    }

    private boolean portOpen(int port, int timeoutMillis) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), timeoutMillis);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private void startStatusMonitor() {
        if (statusTask != null && !statusTask.isDone()) {
            return;
        }
        statusTask = healthExecutor.scheduleWithFixedDelay(this::refreshRuntimeStatus, 0, 5, TimeUnit.SECONDS);
    }

    private void stopStatusMonitor() {
        if (statusTask != null) {
            statusTask.cancel(true);
        }
        healthExecutor.shutdownNow();
    }

    private void updateRuntimeStatus() {
        if (!healthExecutor.isShutdown()) {
            healthExecutor.execute(this::refreshRuntimeStatus);
        }
    }

    private void refreshRuntimeStatus() {
        try {
            if (napcatStatusLabel == null || napcatApiStatusLabel == null
                    || backendStatusLabel == null || backendPortStatusLabel == null) {
                return;
            }
            RuntimeProbeInput input = readRuntimeProbeInput();
            RuntimeProbeResult result = probeRuntimeStatus(input);
            SwingUtilities.invokeLater(() -> applyRuntimeStatus(result));
        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> {
                if (napcatApiStatusLabel != null) {
                    setStatus(napcatApiStatusLabel, "健康检查异常", WARN);
                }
            });
        }
    }

    private RuntimeProbeInput readRuntimeProbeInput() {
        final RuntimeProbeInput[] holder = new RuntimeProbeInput[1];
        Runnable reader = () -> holder[0] = new RuntimeProbeInput(
                parseInt(napcatApiPortField.getText(), 3000, false),
                parseInt(napcatEventPortField.getText(), 3001, false),
                parseInt(backendPortField.getText(), 0, true),
                onebotApiTokenField == null ? "" : new String(onebotApiTokenField.getPassword()).trim()
        );
        if (SwingUtilities.isEventDispatchThread()) {
            reader.run();
        } else {
            try {
                SwingUtilities.invokeAndWait(reader);
            } catch (Exception e) {
                return new RuntimeProbeInput(3000, 3001, 0, "");
            }
        }
        return holder[0];
    }

    private RuntimeProbeResult probeRuntimeStatus(RuntimeProbeInput input) {
        boolean napcatWsOpen = input.napcatEventPort > 0 && portOpen(input.napcatEventPort, 300);
        HttpProbeResult napcatHttp = input.napcatApiPort > 0
                ? probeNapCatHttpApi(input.napcatApiPort, input.onebotApiToken)
                : HttpProbeResult.failed("端口无效", -1);
        boolean backendAlive = backendProcess != null && backendProcess.isAlive();
        String backendPid = backendAlive ? resolveProcessPid(backendProcess) : "";
        boolean backendPortOpen = input.backendPort > 0 && portOpen(input.backendPort, 300);
        return new RuntimeProbeResult(
                napcatWsOpen,
                napcatHttp,
                backendAlive,
                backendPid,
                input.backendPort,
                backendPortOpen
        );
    }

    private HttpProbeResult probeNapCatHttpApi(int port, String token) {
        long startNanos = System.nanoTime();
        HttpURLConnection connection = null;
        try {
            URI uri = new URI("http", null, "127.0.0.1", port, "/get_status", null, null);
            connection = (HttpURLConnection) uri.toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(1500);
            connection.setReadTimeout(3000);
            connection.setRequestProperty("Accept", "application/json");
            if (token != null && !token.trim().isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token.trim());
            }
            int status = connection.getResponseCode();
            closeQuietly(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
            long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            if (status >= 200 && status < 300) {
                return HttpProbeResult.ok(elapsedMillis);
            }
            return HttpProbeResult.failed("HTTP " + status, elapsedMillis);
        } catch (Exception e) {
            long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return HttpProbeResult.failed(message, elapsedMillis);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void closeQuietly(InputStream stream) {
        if (stream == null) {
            return;
        }
        try {
            stream.close();
        } catch (IOException ignored) {
            // Ignore close failures during lightweight health checks.
        }
    }

    private void applyRuntimeStatus(RuntimeProbeResult result) {
        setStatus(napcatStatusLabel,
                "NapCat WS: " + (result.napcatWsOpen ? "运行中" : "未连接"),
                result.napcatWsOpen ? OK : WARN);

        if (result.napcatHttp.ok) {
            setStatus(napcatApiStatusLabel, "NapCat HTTP: 正常 " + result.napcatHttp.elapsedMillis + "ms", OK);
        } else {
            String detail = result.napcatHttp.message == null || result.napcatHttp.message.isEmpty()
                    ? "未连接"
                    : result.napcatHttp.message;
            setStatus(napcatApiStatusLabel, "NapCat HTTP: " + detail, WARN);
        }

        if (result.backendAlive) {
            String pid = result.backendPid.isEmpty() ? "" : " PID " + result.backendPid;
            setStatus(backendStatusLabel, "后端进程: 运行中" + pid, OK);
        } else {
            setStatus(backendStatusLabel, "后端进程: 未启动", MUTED);
        }

        if (result.backendPort <= 0) {
            setStatus(backendPortStatusLabel, "后端端口: 自动分配", MUTED);
        } else {
            setStatus(backendPortStatusLabel,
                    "后端端口 " + result.backendPort + ": " + (result.backendPortOpen ? "可用" : "未连接"),
                    result.backendPortOpen ? OK : WARN);
        }
    }

    private String resolveProcessPid(Process process) {
        try {
            Object pid = Process.class.getMethod("pid").invoke(process);
            return String.valueOf(pid);
        } catch (Exception e) {
            return "";
        }
    }

    private void setStatus(JLabel label, String text, Color color) {
        label.setText(text);
        label.setForeground(color);
        label.setBackground(new Color(248, 250, 252));
    }

    private void setBusy(boolean busy) {
        saveButton.setEnabled(!busy);
        startButton.setEnabled(!busy);
        stopButton.setEnabled(true);
    }

    private void appendLog(String message) {
        String line = "[" + LOG_TIME.format(LocalDateTime.now()) + "] " + message + System.lineSeparator();
        logArea.append(line);
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private void appendLogFromAnyThread(String message) {
        if (SwingUtilities.isEventDispatchThread()) {
            appendLog(message);
        } else {
            SwingUtilities.invokeLater(() -> appendLog(message));
        }
    }

    private void openLogDirectory() {
        try {
            Files.createDirectories(logDir);
            if (!Desktop.isDesktopSupported()) {
                throw new IOException("当前系统不支持打开目录。");
            }
            Desktop.getDesktop().open(logDir.toFile());
        } catch (Exception e) {
            showError("打开日志目录失败。", e);
        }
    }

    private void openNapCatWebUi() {
        try {
            String url = napcatWebUiField == null ? "" : napcatWebUiField.getText().trim();
            if (url.isEmpty()) {
                throw new IOException("尚未检测到 NapCat WebUI 地址，请先启动 NapCat。");
            }
            if (!Desktop.isDesktopSupported()) {
                throw new IOException("当前系统不支持打开浏览器。");
            }
            Desktop.getDesktop().browse(URI.create(url));
            appendLog("已打开 NapCat WebUI: " + url);
        } catch (Exception e) {
            showError("打开 NapCat WebUI 失败。", e instanceof Exception ? (Exception) e : new Exception(e));
        }
    }

    private void uninstallApplication() {
        int choice = JOptionPane.showConfirmDialog(
                frame,
                "将先停止当前由启动器管理的服务，然后打开 Windows 卸载程序列表。\n\n"
                        + "如果你当前使用的是 app-image 可运行目录，Windows 不会显示卸载项，直接删除 QQRobot 目录即可。",
                "卸载 QQRobot",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }

        stopAll();
        try {
            new ProcessBuilder("control.exe", "appwiz.cpl").start();
            appendLog("已打开 Windows 程序卸载列表，请选择 QQRobot 执行卸载。");
        } catch (IOException e) {
            showError("打开 Windows 卸载列表失败。", e);
        }
    }

    private void showError(String message, Exception e) {
        String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        if (logArea != null) {
            appendLog(message + " " + detail);
        }
        JOptionPane.showMessageDialog(frame, message + "\n\n" + detail, "错误", JOptionPane.ERROR_MESSAGE);
    }

    private String requireText(JTextField field, String label) {
        String value = field.getText().trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException(label + "不能为空。");
        }
        return value;
    }

    private String requireDigits(JTextField field, String label) {
        String value = requireText(field, label);
        if (!value.matches("\\d+")) {
            throw new IllegalArgumentException(label + "只能填写数字。");
        }
        return value;
    }

    private int parsePort(JTextField field, String label, boolean allowZero) {
        String value = requireText(field, label);
        int port = parseInt(value, -1, allowZero);
        int min = allowZero ? 0 : 1;
        if (port < min || port > 65535) {
            throw new IllegalArgumentException(label + "必须在 " + min + "-65535 之间。");
        }
        return port;
    }

    private int parseInt(String value, int defaultValue, boolean allowZero) {
        try {
            int parsed = Integer.parseInt(value.trim());
            if (!allowZero && parsed == 0) {
                return defaultValue;
            }
            return parsed;
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private String yamlQuoted(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private String jsonQuoted(String value) {
        return "\"" + value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n") + "\"";
    }

    private String resolveJavaExecutable() throws IOException {
        JdkRuntime explicit = resolveConfiguredJava(System.getProperty("QQROBOT_JAVA"), "系统属性 QQROBOT_JAVA");
        if (isQualifiedJava(explicit)) {
            return explicit.javaExe.toString();
        }

        explicit = resolveConfiguredJava(System.getenv("QQROBOT_JAVA"), "环境变量 QQROBOT_JAVA");
        if (isQualifiedJava(explicit)) {
            return explicit.javaExe.toString();
        }

        JdkRuntime current = resolveJavaHome(Paths.get(System.getProperty("java.home", "")), "当前启动器 java.home");
        if (isQualifiedJava(current)) {
            return current.javaExe.toString();
        }

        JdkRuntime javaHome = resolveConfiguredJava(System.getenv("JAVA_HOME"), "环境变量 JAVA_HOME");
        if (isQualifiedJava(javaHome)) {
            return javaHome.javaExe.toString();
        }

        JdkRuntime scanned = scanJavaRuntimes().stream()
                .filter(this::isQualifiedJava)
                .max(this::compareJavaRuntime)
                .orElse(null);
        if (scanned != null) {
            return scanned.javaExe.toString();
        }

        throw new IOException("未找到 Java 17+ 运行时，后端需要 JDK 21/Java 17 以上。"
                + "请安装 JDK 21，或设置 QQROBOT_JAVA 指向 java.exe/JDK 目录。"
                + " 当前 java.home=" + System.getProperty("java.home")
                + ", JAVA_HOME=" + System.getenv("JAVA_HOME"));
    }

    private boolean isQualifiedJava(JdkRuntime runtime) {
        return runtime != null && runtime.major >= MIN_BACKEND_JAVA_MAJOR && Files.isRegularFile(runtime.javaExe);
    }

    private JdkRuntime resolveConfiguredJava(String value, String source) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        Path path = Paths.get(value.trim()).toAbsolutePath().normalize();
        if (Files.isRegularFile(path)) {
            Path bin = path.getParent();
            Path home = bin == null ? null : bin.getParent();
            return home == null ? null : resolveJavaHome(home, source);
        }
        return resolveJavaHome(path, source);
    }

    private JdkRuntime resolveJavaHome(Path home, String source) {
        if (home == null) {
            return null;
        }
        Path normalized = home.toAbsolutePath().normalize();
        Path javaExe = normalized.resolve("bin").resolve("java.exe");
        if (!Files.isRegularFile(javaExe)) {
            return null;
        }
        String version = readJavaVersion(normalized);
        int major = parseJavaMajor(version);
        if (major <= 0) {
            return null;
        }
        return new JdkRuntime(normalized, javaExe, version, major, source);
    }

    private List<JdkRuntime> scanJavaRuntimes() {
        Set<Path> candidates = new LinkedHashSet<>();
        addJavaRootCandidates(candidates, Paths.get(System.getProperty("user.home", ""), ".jdks"));
        addJavaRootCandidates(candidates, Paths.get("C:\\Program Files\\Java"));
        addJavaRootCandidates(candidates, Paths.get("C:\\Program Files\\Eclipse Adoptium"));
        addJavaRootCandidates(candidates, Paths.get("C:\\Program Files\\Microsoft"));

        List<JdkRuntime> runtimes = new ArrayList<>();
        for (Path candidate : candidates) {
            JdkRuntime runtime = resolveJavaHome(candidate, "扫描目录");
            if (runtime != null) {
                runtimes.add(runtime);
            }
        }
        return runtimes;
    }

    private void addJavaRootCandidates(Set<Path> candidates, Path root) {
        if (root == null || !Files.isDirectory(root)) {
            return;
        }
        candidates.add(root.toAbsolutePath().normalize());
        try (Stream<Path> children = Files.list(root)) {
            children.filter(Files::isDirectory)
                    .map(path -> path.toAbsolutePath().normalize())
                    .forEach(candidates::add);
        } catch (IOException ignored) {
            // Ignore unreadable installation roots and continue scanning the rest.
        }
    }

    private String readJavaVersion(Path javaHome) {
        Path release = javaHome.resolve("release");
        if (!Files.isRegularFile(release) && javaHome.getParent() != null) {
            release = javaHome.getParent().resolve("release");
        }
        if (!Files.isRegularFile(release)) {
            return "";
        }
        try {
            for (String line : Files.readAllLines(release, StandardCharsets.UTF_8)) {
                if (line.startsWith("JAVA_VERSION=")) {
                    return line.substring("JAVA_VERSION=".length()).replace("\"", "").trim();
                }
            }
        } catch (IOException ignored) {
            return "";
        }
        return "";
    }

    private int parseJavaMajor(String version) {
        if (version == null || version.trim().isEmpty()) {
            return -1;
        }
        String cleaned = version.trim();
        if (cleaned.startsWith("1.")) {
            return parseLeadingInt(cleaned.substring(2));
        }
        return parseLeadingInt(cleaned);
    }

    private int parseLeadingInt(String value) {
        int end = 0;
        while (end < value.length() && Character.isDigit(value.charAt(end))) {
            end++;
        }
        if (end == 0) {
            return -1;
        }
        try {
            return Integer.parseInt(value.substring(0, end));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private int compareJavaRuntime(JdkRuntime left, JdkRuntime right) {
        int versionCompare = compareVersion(left.version, right.version);
        if (versionCompare != 0) {
            return versionCompare;
        }
        return left.home.toString().compareToIgnoreCase(right.home.toString());
    }

    private int compareVersion(String left, String right) {
        int[] leftParts = parseVersionParts(left);
        int[] rightParts = parseVersionParts(right);
        for (int i = 0; i < leftParts.length; i++) {
            int compare = Integer.compare(leftParts[i], rightParts[i]);
            if (compare != 0) {
                return compare;
            }
        }
        return 0;
    }

    private int[] parseVersionParts(String version) {
        int[] parts = new int[] {0, 0, 0, 0};
        if (version == null) {
            return parts;
        }
        Matcher matcher = Pattern.compile("\\d+").matcher(version);
        int index = 0;
        while (matcher.find() && index < parts.length) {
            try {
                parts[index] = Integer.parseInt(matcher.group());
            } catch (NumberFormatException ignored) {
                parts[index] = 0;
            }
            index++;
        }
        if (parts[0] == 1 && parts[1] > 0) {
            parts[0] = parts[1];
            parts[1] = 0;
        }
        return parts;
    }

    private Path resolveDataHome() {
        String override = System.getProperty("qqrobot.data.dir");
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override).toAbsolutePath().normalize();
        }

        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.trim().isEmpty()) {
            return Paths.get(appData).resolve("QQRobot").toAbsolutePath().normalize();
        }
        return Paths.get(System.getProperty("user.home"), ".qqrobot").toAbsolutePath().normalize();
    }

    private Path resolveBackendJar() {
        String override = System.getProperty("qqrobot.backend.jar");
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override).toAbsolutePath().normalize();
        }

        Path appDir = resolveApplicationDir();
        List<Path> candidates = Arrays.asList(
                appDir.resolve("backend").resolve("qq-robot-1.0.0.jar"),
                appDir.resolve("qq-robot-1.0.0.jar"),
                Paths.get("target").resolve("qq-robot-1.0.0.jar").toAbsolutePath().normalize()
        );
        return candidates.stream()
                .filter(Files::isRegularFile)
                .findFirst()
                .orElse(candidates.get(0));
    }

    private Path resolveBundledNapCatZip() {
        Path appDir = resolveApplicationDir();
        List<Path> candidates = Arrays.asList(
                appDir.resolve("napcat").resolve("NapCat.Shell.Windows.OneKey.zip"),
                appDir.resolve("NapCat.Shell.Windows.OneKey.zip"),
                Paths.get("NapCat.Shell.Windows.OneKey.zip").toAbsolutePath().normalize()
        );
        return candidates.stream()
                .filter(Files::isRegularFile)
                .findFirst()
                .orElse(candidates.get(0));
    }

    private String defaultNapCatPath() {
        return dataHome.resolve("napcat").toString();
    }

    private Path resolveApplicationDir() {
        try {
            URI uri = QqRobotLauncher.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            Path source = Paths.get(uri).toAbsolutePath().normalize();
            if (Files.isRegularFile(source)) {
                return source.getParent();
            }
            return source;
        } catch (URISyntaxException | IllegalArgumentException e) {
            return Paths.get("").toAbsolutePath().normalize();
        }
    }

    private interface LogSink {
        void log(String message);
    }

    private static final class Settings {
        private String napcatPath = "";
        private String botQq = "730658428";
        private String sourceGroupId = "1075341504";
        private String serviceGroupId = "390076768";
        private String targetBotQq = "3200511676";
        private String dbHost = "localhost";
        private int dbPort = 3306;
        private String dbName = "qq_robot";
        private String dbUser = "root";
        private String dbPassword = "1234";
        private int napcatApiPort = 3000;
        private int napcatEventPort = 3001;
        private String onebotApiToken = "";
        private int backendPort = 0;
    }

    private static final class RuntimeProbeInput {
        private final int napcatApiPort;
        private final int napcatEventPort;
        private final int backendPort;
        private final String onebotApiToken;

        private RuntimeProbeInput(int napcatApiPort, int napcatEventPort, int backendPort, String onebotApiToken) {
            this.napcatApiPort = napcatApiPort;
            this.napcatEventPort = napcatEventPort;
            this.backendPort = backendPort;
            this.onebotApiToken = onebotApiToken;
        }
    }

    private static final class RuntimeProbeResult {
        private final boolean napcatWsOpen;
        private final HttpProbeResult napcatHttp;
        private final boolean backendAlive;
        private final String backendPid;
        private final int backendPort;
        private final boolean backendPortOpen;

        private RuntimeProbeResult(boolean napcatWsOpen,
                                   HttpProbeResult napcatHttp,
                                   boolean backendAlive,
                                   String backendPid,
                                   int backendPort,
                                   boolean backendPortOpen) {
            this.napcatWsOpen = napcatWsOpen;
            this.napcatHttp = napcatHttp;
            this.backendAlive = backendAlive;
            this.backendPid = backendPid;
            this.backendPort = backendPort;
            this.backendPortOpen = backendPortOpen;
        }
    }

    private static final class HttpProbeResult {
        private final boolean ok;
        private final long elapsedMillis;
        private final String message;

        private HttpProbeResult(boolean ok, long elapsedMillis, String message) {
            this.ok = ok;
            this.elapsedMillis = elapsedMillis;
            this.message = message;
        }

        private static HttpProbeResult ok(long elapsedMillis) {
            return new HttpProbeResult(true, elapsedMillis, "");
        }

        private static HttpProbeResult failed(String message, long elapsedMillis) {
            return new HttpProbeResult(false, elapsedMillis, message);
        }
    }

    private static final class JdkRuntime {
        private final Path home;
        private final Path javaExe;
        private final String version;
        private final int major;
        private final String source;

        private JdkRuntime(Path home, Path javaExe, String version, int major, String source) {
            this.home = home;
            this.javaExe = javaExe;
            this.version = version;
            this.major = major;
            this.source = source;
        }
    }

    private static final class NapCatPaths {
        private final Path shell;
        private final Path app;
        private final Path qq;
        private final Path launcher;
        private final Path hook;
        private final Path main;
        private final Path patchPackage;
        private final Path loadScript;

        private NapCatPaths(Path shell, Path app, Path qq, Path launcher, Path hook, Path main,
                            Path patchPackage, Path loadScript) {
            this.shell = shell;
            this.app = app;
            this.qq = qq;
            this.launcher = launcher;
            this.hook = hook;
            this.main = main;
            this.patchPackage = patchPackage;
            this.loadScript = loadScript;
        }
    }
}
