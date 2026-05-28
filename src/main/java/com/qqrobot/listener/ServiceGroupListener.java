package com.qqrobot.listener;

import com.qqrobot.config.AppConfig;
import com.qqrobot.model.DailyStatistics;
import com.qqrobot.service.StatisticsService;
import love.forte.simbot.quantcat.common.annotations.Listener;
import love.forte.simbot.component.onebot.v11.core.event.message.OneBotGroupMessageEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.text.DecimalFormat;

/**
 * 小群指令响应:
 * - "今日战绩" → 查询当天自己的战绩
 * - "查询玩家名" → 查询指定玩家当天的战绩
 */
@Component
public class ServiceGroupListener {

    private static final Logger log = LoggerFactory.getLogger(ServiceGroupListener.class);
    private static final DecimalFormat DF = new DecimalFormat("#0.00");

    private final AppConfig config;
    private final StatisticsService statisticsService;

    public ServiceGroupListener(AppConfig config, StatisticsService statisticsService) {
        this.config = config;
        this.statisticsService = statisticsService;
    }

    @Listener
    public void onGroupMessage(OneBotGroupMessageEvent event) {
        try {
            String groupId = event.getGroupId().toString();
            String senderId = event.getAuthorId().toString();
            String message = event.getMessageContent().getPlainText().trim();

            if (!config.getServiceGroupId().equals(groupId)) return;
            if (config.getBotQq().equals(senderId)) return;

            String reply;

            if (message.startsWith("查询")) {
                String playerName = message.substring(2).trim();
                if (playerName.isEmpty()) {
                    reply = "格式: 查询玩家名";
                } else {
                    log.info("检测到按名查询指令, groupId={}, senderId={}, playerName={}", groupId, senderId, playerName);
                    DailyStatistics stats = statisticsService.getTodayStatisticsByName(playerName);
                    reply = formatStatisticsByName(playerName, stats);
                }
            } else if (message.contains("今日战绩")) {
                log.info("检测到今日战绩查询指令, groupId={}, senderId={}", groupId, senderId);
                DailyStatistics stats = statisticsService.getTodayStatistics(senderId);
                reply = formatStatistics(senderId, stats);
            } else {
                return;
            }

            event.replyAsync(reply);

        } catch (Exception e) {
            log.error("小群消息处理异常", e);
        }
    }

    private String formatStatistics(String playerQq, DailyStatistics stats) {
        if (stats.getTotalGames() == 0) {
            return String.format("QQ %s 今日暂无对局记录，快去打两把吧~", playerQq);
        }

        return formatCommon("QQ: " + playerQq, stats);
    }

    private String formatStatisticsByName(String playerName, DailyStatistics stats) {
        if (stats.getTotalGames() == 0) {
            return String.format("玩家 %s 今日暂无对局记录", playerName);
        }

        return formatCommon(playerName, stats);
    }

    private String formatCommon(String label, DailyStatistics stats) {
        return String.format(
                "【今日战绩】%s\n" +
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
}
