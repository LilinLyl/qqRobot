package com.qqrobot.service;

import com.qqrobot.model.RankingEntry;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;

@Service
public class ReportMessageService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final StatisticsService statisticsService;

    public ReportMessageService(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    public String buildDailyReport() {
        LocalDate today = LocalDate.now(ZONE);
        List<RankingEntry> ranking = statisticsService.getRanking(today, today.plusDays(1), 10);
        return formatRanking("【日麻日报】" + today.format(DATE_FORMATTER), ranking);
    }

    public String buildWeeklyReport() {
        LocalDate today = LocalDate.now(ZONE);
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusWeeks(1);
        List<RankingEntry> ranking = statisticsService.getRanking(weekStart, weekEnd, 10);
        return formatRanking("【日麻周报】" + weekStart.format(DATE_FORMATTER) + " ~ " + weekEnd.minusDays(1).format(DATE_FORMATTER), ranking);
    }

    public String formatRanking(String title, List<RankingEntry> ranking) {
        if (ranking == null || ranking.isEmpty()) {
            return title + "\n暂无对局记录";
        }

        StringBuilder sb = new StringBuilder();
        sb.append(title).append('\n');
        sb.append("━━━━━━━━━━━━━━").append('\n');
        for (RankingEntry entry : ranking) {
            sb.append(entry.getRank())
                    .append(". ")
                    .append(entry.getDisplayName())
                    .append("  总得点:")
                    .append(entry.getStatistics().getTotalScore())
                    .append("  均顺:")
                    .append(formatDouble(entry.getStatistics().getAvgPlacement()))
                    .append("  一位率:")
                    .append(formatDouble(entry.getStatistics().getFirstRate() * 100))
                    .append("%  局数:")
                    .append(entry.getStatistics().getTotalGames())
                    .append('\n');
        }
        return sb.toString().trim();
    }

    private String formatDouble(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
