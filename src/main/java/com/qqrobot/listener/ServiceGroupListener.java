package com.qqrobot.listener;

import com.qqrobot.config.AppConfig;
import com.qqrobot.model.BindingResult;
import com.qqrobot.model.DailyStatistics;
import com.qqrobot.model.GameRecordDO;
import com.qqrobot.model.RankingEntry;
import com.qqrobot.service.OneBotMessageSender;
import com.qqrobot.service.PlayerBindingService;
import com.qqrobot.service.ReportMessageService;
import com.qqrobot.service.StatCardService;
import com.qqrobot.service.StatisticsService;
import com.qqrobot.util.MessageSanitizer;
import love.forte.simbot.component.onebot.v11.core.event.message.OneBotGroupMessageEvent;
import love.forte.simbot.quantcat.common.annotations.Listener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.text.DecimalFormat;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.List;

/**
 * 小群指令响应，只处理"/"开头的指令。
 */
@Component
public class ServiceGroupListener {

    private static final Logger log = LoggerFactory.getLogger(ServiceGroupListener.class);
    private static final DecimalFormat DF = new DecimalFormat("#0.00");
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final String HELP = """
            【帮助】
            /今日战绩 - 查询自己的今日战绩
            /昨日战绩 - 查询自己的昨日战绩
            /本周战绩 - 查询自己的本周战绩
            /本月战绩 - 查询自己的本月战绩
            /日期战绩 2026-06-09 [玩家名] - 查询指定日期
            /近10局 - 查询自己最近10局
            /查询玩家名 - 查询玩家今日战绩
            /绑定 玩家名 - 绑定自己的对局玩家名
            /解绑 玩家名 - 解绑单个玩家名
            /解绑 全部 - 清空自己的绑定
            /我的绑定 - 查看自己的绑定
            /今日排行 - 今日排行榜
            /本周排行 - 本周排行榜
            /本月排行 - 本月排行榜
            /战绩卡 - 生成今日图片战绩卡
            /日报 - 手动查看今日日报
            /周报 - 手动查看本周周报
            """;

    private final AppConfig config;
    private final StatisticsService statisticsService;
    private final PlayerBindingService playerBindingService;
    private final ReportMessageService reportMessageService;
    private final StatCardService statCardService;
    private final OneBotMessageSender oneBotMessageSender;

    public ServiceGroupListener(AppConfig config,
                                StatisticsService statisticsService,
                                PlayerBindingService playerBindingService,
                                ReportMessageService reportMessageService,
                                StatCardService statCardService,
                                OneBotMessageSender oneBotMessageSender) {
        this.config = config;
        this.statisticsService = statisticsService;
        this.playerBindingService = playerBindingService;
        this.reportMessageService = reportMessageService;
        this.statCardService = statCardService;
        this.oneBotMessageSender = oneBotMessageSender;
    }

    @Listener
    public void onGroupMessage(OneBotGroupMessageEvent event) {
        try {
            String groupId = event.getGroupId().toString();
            String senderId = event.getAuthorId().toString();
            String message = plainText(event);

            if (!config.getServiceGroupId().equals(groupId)) return;
            if (config.getBotQq().equals(senderId)) return;
            if (message.isEmpty()) return;
            if (!message.startsWith("/")) return;

            String reply = handleCommand(groupId, senderId, message.substring(1).trim());
            if (reply != null && !reply.isBlank()) {
                event.replyAsync(MessageSanitizer.sanitize(reply));
            }
        } catch (Exception e) {
            log.error("小群消息处理异常", e);
            event.replyAsync(MessageSanitizer.sanitize(helpWithError("指令处理异常，请稍后重试")));
        }
    }

    private String handleCommand(String groupId, String senderId, String commandLine) {
        if (commandLine.isEmpty() || isHelpCommand(commandLine)) {
            return HELP;
        }

        if (commandLine.startsWith("绑定") || commandLine.startsWith("别名")) {
            return bindNames(senderId, argumentAfter(commandLine, commandLine.startsWith("绑定") ? "绑定" : "别名"));
        }
        if (commandLine.startsWith("解绑")) {
            return unbindName(senderId, argumentAfter(commandLine, "解绑"));
        }
        if ("我的绑定".equals(commandLine)) {
            return formatMyBindings(senderId);
        }

        if ("今日战绩".equals(commandLine)) {
            LocalDate today = LocalDate.now(ZONE);
            return formatStatistics("今日战绩", "QQ: " + senderId, statisticsService.getStatisticsByDate(senderId, today));
        }
        if ("昨日战绩".equals(commandLine)) {
            LocalDate yesterday = LocalDate.now(ZONE).minusDays(1);
            return formatStatistics("昨日战绩", "QQ: " + senderId, statisticsService.getStatisticsByDate(senderId, yesterday));
        }
        if ("本周战绩".equals(commandLine)) {
            LocalDate start = weekStart(LocalDate.now(ZONE));
            return formatStatistics("本周战绩", "QQ: " + senderId, statisticsService.getStatisticsByDateRange(senderId, start, start.plusWeeks(1)));
        }
        if ("本月战绩".equals(commandLine)) {
            LocalDate start = LocalDate.now(ZONE).withDayOfMonth(1);
            return formatStatistics("本月战绩", "QQ: " + senderId, statisticsService.getStatisticsByDateRange(senderId, start, start.plusMonths(1)));
        }
        if (commandLine.startsWith("日期战绩")) {
            return handleDateStatistics(senderId, argumentAfter(commandLine, "日期战绩"));
        }
        if (commandLine.startsWith("查询")) {
            return handleNameQuery(argumentAfter(commandLine, "查询"));
        }
        if (commandLine.matches("近\\d+局")) {
            return handleRecent(senderId, commandLine);
        }

        if ("今日排行".equals(commandLine)) {
            LocalDate today = LocalDate.now(ZONE);
            return formatRanking("【今日排行】" + today.format(DATE_FORMATTER), today, today.plusDays(1));
        }
        if ("本周排行".equals(commandLine)) {
            LocalDate start = weekStart(LocalDate.now(ZONE));
            return formatRanking("【本周排行】" + start.format(DATE_FORMATTER) + " ~ " + start.plusDays(6).format(DATE_FORMATTER), start, start.plusWeeks(1));
        }
        if ("本月排行".equals(commandLine)) {
            LocalDate start = LocalDate.now(ZONE).withDayOfMonth(1);
            return formatRanking("【本月排行】" + start.format(DATE_FORMATTER), start, start.plusMonths(1));
        }
        if ("日报".equals(commandLine)) {
            return reportMessageService.buildDailyReport();
        }
        if ("周报".equals(commandLine)) {
            return reportMessageService.buildWeeklyReport();
        }
        if ("战绩卡".equals(commandLine)) {
            return sendStatCard(groupId, senderId);
        }

        return helpWithError("未知指令: /" + commandLine);
    }

    private String plainText(OneBotGroupMessageEvent event) {
        try {
            String text = event.getMessageContent().getPlainText();
            return text == null ? "" : text.trim();
        } catch (Exception e) {
            log.warn("读取群消息纯文本失败", e);
            return "";
        }
    }

    private String bindNames(String senderId, String rawNames) {
        List<String> names = splitNames(rawNames);
        if (names.isEmpty()) {
            return helpWithError("格式错误: /绑定 玩家名");
        }

        StringBuilder sb = new StringBuilder();
        for (String name : names) {
            BindingResult result = playerBindingService.bindPlayerName(senderId, name);
            sb.append(result.getMessage()).append('\n');
        }
        return sb.toString().trim();
    }

    private String unbindName(String senderId, String rawName) {
        if (rawName == null || rawName.trim().isEmpty()) {
            return helpWithError("格式错误: /解绑 玩家名");
        }
        if ("全部".equals(rawName.trim())) {
            return playerBindingService.unbindAll(senderId).getMessage();
        }
        return playerBindingService.unbindPlayerName(senderId, rawName).getMessage();
    }

    private String formatMyBindings(String senderId) {
        List<String> names = playerBindingService.getBoundPlayerNames(senderId);
        if (names.isEmpty()) {
            return "你还没有绑定玩家名，发送 /绑定 玩家名 进行绑定";
        }
        return "你的绑定:\n" + String.join("\n", names);
    }

    private String handleNameQuery(String playerName) {
        if (playerName == null || playerName.trim().isEmpty()) {
            return helpWithError("格式错误: /查询玩家名");
        }
        LocalDate today = LocalDate.now(ZONE);
        DailyStatistics stats = statisticsService.getStatisticsByNameAndDate(playerName.trim(), today);
        return formatStatistics("今日战绩", playerName.trim(), stats);
    }

    private String handleDateStatistics(String senderId, String args) {
        String[] parts = args == null ? new String[0] : args.trim().split("\\s+", 2);
        if (parts.length == 0 || parts[0].isBlank()) {
            return helpWithError("格式错误: /日期战绩 2026-06-09 [玩家名]");
        }

        try {
            LocalDate date = LocalDate.parse(parts[0], DATE_FORMATTER);
            if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                String playerName = parts[1].trim();
                return formatStatistics("日期战绩 " + date.format(DATE_FORMATTER), playerName, statisticsService.getStatisticsByNameAndDate(playerName, date));
            }
            return formatStatistics("日期战绩 " + date.format(DATE_FORMATTER), "QQ: " + senderId, statisticsService.getStatisticsByDate(senderId, date));
        } catch (DateTimeParseException e) {
            return helpWithError("日期格式错误，请使用 yyyy-MM-dd，例如 /日期战绩 2026-06-09");
        }
    }

    private String handleRecent(String senderId, String commandLine) {
        int limit;
        try {
            limit = Integer.parseInt(commandLine.substring(1, commandLine.length() - 1));
        } catch (NumberFormatException e) {
            return helpWithError("格式错误: /近10局");
        }
        List<GameRecordDO> records = statisticsService.getRecentRecords(senderId, limit);
        if (records.isEmpty()) {
            return "最近暂无对局记录。若历史记录没有QQ，请先使用 /绑定 玩家名";
        }

        StringBuilder sb = new StringBuilder("【近").append(Math.min(limit, 50)).append("局】QQ: ").append(senderId).append('\n');
        for (int i = 0; i < records.size(); i++) {
            GameRecordDO record = records.get(i);
            sb.append(i + 1)
                    .append(". ")
                    .append(record.getGameTime() == null ? "--" : record.getGameTime().format(DateTimeFormatter.ofPattern("MM-dd HH:mm")))
                    .append("  ")
                    .append(record.getPlacement())
                    .append("位  ")
                    .append(record.getScore())
                    .append("  ")
                    .append(record.getPlayerName())
                    .append('\n');
        }
        return sb.toString().trim();
    }

    private String sendStatCard(String groupId, String senderId) {
        LocalDate today = LocalDate.now(ZONE);
        DailyStatistics stats = statisticsService.getStatisticsByDate(senderId, today);
        if (stats.getTotalGames() == 0) {
            return "今日暂无对局记录，无法生成战绩卡。若历史记录没有QQ，请先使用 /绑定 玩家名";
        }

        try {
            List<GameRecordDO> recentRecords = statisticsService.getRecentRecords(senderId, 8);
            Path cardPath = statCardService.generateCard("今日战绩卡", "QQ: " + senderId, stats, recentRecords);
            boolean sent = oneBotMessageSender.sendGroupImage(groupId, cardPath);
            if (sent) {
                return null;
            }
            return "战绩卡已生成，但图片发送失败: " + cardPath;
        } catch (Exception e) {
            log.error("生成或发送战绩卡失败, senderId={}", senderId, e);
            return "战绩卡生成失败，请稍后重试";
        }
    }

    private String formatRanking(String title, LocalDate startDate, LocalDate endDateExclusive) {
        List<RankingEntry> ranking = statisticsService.getRanking(startDate, endDateExclusive, 10);
        return reportMessageService.formatRanking(title, ranking);
    }

    private String formatStatistics(String title, String label, DailyStatistics stats) {
        if (stats.getTotalGames() == 0) {
            return label + " 暂无对局记录。若查询自己的记录，请先使用 /绑定 玩家名";
        }

        return String.format(
                "【%s】%s\n" +
                "━━━━━━━━━━━━━━\n" +
                "总局数: %d\n" +
                "一位率: %s%% (%d/%d)\n" +
                "平均顺位: %s\n" +
                "总得点: %d\n" +
                "平均得点: %s\n" +
                "最高得点: %d\n" +
                "最低得点: %d\n" +
                "━━━━━━━━━━━━━━\n" +
                "1位×%d  2位×%d  3位×%d  4位×%d",
                title,
                label,
                stats.getTotalGames(),
                DF.format(stats.getFirstRate() * 100), stats.getFirstCount(), stats.getTotalGames(),
                DF.format(stats.getAvgPlacement()),
                stats.getTotalScore(),
                DF.format(stats.getAvgScore()),
                stats.getMaxScore(),
                stats.getMinScore(),
                stats.getFirstCount(), stats.getSecondCount(), stats.getThirdCount(), stats.getFourthCount()
        );
    }

    private List<String> splitNames(String rawNames) {
        if (rawNames == null || rawNames.trim().isEmpty()) {
            return List.of();
        }
        return Arrays.stream(rawNames.split("[,，、]"))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .toList();
    }

    private String argumentAfter(String commandLine, String command) {
        return commandLine.length() <= command.length() ? "" : commandLine.substring(command.length()).trim();
    }

    private String helpWithError(String error) {
        return error + "\n\n" + HELP;
    }

    private boolean isHelpCommand(String commandLine) {
        return "help".equalsIgnoreCase(commandLine) || "帮助".equals(commandLine);
    }

    private LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
