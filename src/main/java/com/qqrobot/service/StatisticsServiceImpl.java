package com.qqrobot.service;

import com.qqrobot.mapper.GameRecordMapper;
import com.qqrobot.model.DailyStatistics;
import com.qqrobot.model.GameRecordDO;
import com.qqrobot.model.PlayerBindingDO;
import com.qqrobot.model.RankingEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StatisticsServiceImpl implements StatisticsService {

    private static final Logger log = LoggerFactory.getLogger(StatisticsServiceImpl.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final GameRecordMapper mapper;
    private final PlayerBindingService playerBindingService;

    public StatisticsServiceImpl(GameRecordMapper mapper, PlayerBindingService playerBindingService) {
        this.mapper = mapper;
        this.playerBindingService = playerBindingService;
    }

    @Override
    public DailyStatistics getTodayStatisticsByName(String playerName) {
        return getStatisticsByNameAndDate(playerName, LocalDate.now(ZONE));
    }

    private DailyStatistics aggregate(List<GameRecordDO> records) {
        int totalGames = records.size();
        int firstCount = 0, secondCount = 0, thirdCount = 0, fourthCount = 0;
        double totalPlacement = 0.0;
        IntSummaryStatistics scoreStats = new IntSummaryStatistics();

        for (GameRecordDO r : records) {
            switch (r.getPlacement()) {
                case 1: firstCount++; break;
                case 2: secondCount++; break;
                case 3: thirdCount++; break;
                case 4: fourthCount++; break;
            }
            totalPlacement += r.getPlacement();
            scoreStats.accept(r.getScore());
        }

        return DailyStatistics.builder()
                .totalGames(totalGames)
                .firstCount(firstCount)
                .secondCount(secondCount)
                .thirdCount(thirdCount)
                .fourthCount(fourthCount)
                .firstRate(totalGames > 0 ? (double) firstCount / totalGames : 0.0)
                .avgPlacement(totalGames > 0 ? totalPlacement / totalGames : 0.0)
                .totalScore((int) scoreStats.getSum())
                .avgScore(scoreStats.getCount() > 0 ? scoreStats.getAverage() : 0.0)
                .maxScore(scoreStats.getCount() > 0 ? scoreStats.getMax() : 0)
                .minScore(scoreStats.getCount() > 0 ? scoreStats.getMin() : 0)
                .build();
    }

    @Override
    public DailyStatistics getTodayStatistics(String playerQq) {
        return getStatisticsByDate(playerQq, LocalDate.now(ZONE));
    }

    @Override
    public DailyStatistics getStatisticsByDate(String playerQq, LocalDate date) {
        return getStatisticsByDateRange(playerQq, date, date.plusDays(1));
    }

    @Override
    public DailyStatistics getStatisticsByNameAndDate(String playerName, LocalDate date) {
        return getStatisticsByNameAndDateRange(playerName, date, date.plusDays(1));
    }

    @Override
    public DailyStatistics getStatisticsByDateRange(String playerQq, LocalDate startDate, LocalDate endDateExclusive) {
        LocalDateTime startTime = LocalDateTime.of(startDate, LocalTime.MIN);
        LocalDateTime endTime = LocalDateTime.of(endDateExclusive, LocalTime.MIN);
        List<String> playerNames = playerBindingService.getBoundPlayerNames(playerQq);

        log.info("按QQ查询: playerQq='{}', aliases={}, start={}, end={}", playerQq, playerNames, startTime, endTime);

        try {
            List<GameRecordDO> records = mapper.selectByPlayerAndDate(playerQq, playerNames, startTime, endTime);
            log.info("按QQ查询结果: {} 条记录", records.size());
            return records.isEmpty() ? DailyStatistics.empty() : aggregate(records);
        } catch (Exception e) {
            log.error("按QQ查询战绩异常, playerQq={}, start={}, end={}", playerQq, startTime, endTime, e);
            return DailyStatistics.empty();
        }
    }

    @Override
    public DailyStatistics getStatisticsByNameAndDateRange(String playerName, LocalDate startDate, LocalDate endDateExclusive) {
        LocalDateTime startTime = LocalDateTime.of(startDate, LocalTime.MIN);
        LocalDateTime endTime = LocalDateTime.of(endDateExclusive, LocalTime.MIN);

        log.info("按名查询: playerName='{}', start={}, end={}", playerName, startTime, endTime);

        try {
            List<GameRecordDO> records = mapper.selectByPlayerNameAndDate(playerName, startTime, endTime);
            log.info("按名查询结果: {} 条记录", records.size());
            return records.isEmpty() ? DailyStatistics.empty() : aggregate(records);
        } catch (Exception e) {
            log.error("按名查询战绩异常, playerName={}, start={}, end={}", playerName, startTime, endTime, e);
            return DailyStatistics.empty();
        }
    }

    @Override
    public List<GameRecordDO> getRecentRecords(String playerQq, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        List<String> playerNames = playerBindingService.getBoundPlayerNames(playerQq);

        try {
            return mapper.selectRecentByPlayer(playerQq, playerNames, safeLimit);
        } catch (Exception e) {
            log.error("查询最近记录异常, playerQq={}, limit={}", playerQq, safeLimit, e);
            return List.of();
        }
    }

    @Override
    public List<RankingEntry> getRanking(LocalDate startDate, LocalDate endDateExclusive, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        LocalDateTime startTime = LocalDateTime.of(startDate, LocalTime.MIN);
        LocalDateTime endTime = LocalDateTime.of(endDateExclusive, LocalTime.MIN);

        try {
            List<GameRecordDO> records = mapper.selectByDateRange(startTime, endTime);
            if (records.isEmpty()) {
                return List.of();
            }

            List<PlayerBindingDO> bindings = playerBindingService.getAllBindings();
            Map<String, String> nameToQq = bindings.stream()
                    .collect(Collectors.toMap(
                            PlayerBindingDO::getPlayerName,
                            PlayerBindingDO::getPlayerQq,
                            (left, right) -> left
                    ));
            Map<String, List<String>> qqToNames = bindings.stream()
                    .collect(Collectors.groupingBy(
                            PlayerBindingDO::getPlayerQq,
                            LinkedHashMap::new,
                            Collectors.mapping(PlayerBindingDO::getPlayerName, Collectors.toList())
                    ));

            Map<String, List<GameRecordDO>> grouped = new LinkedHashMap<>();
            Map<String, String> displayNames = new LinkedHashMap<>();
            for (GameRecordDO record : records) {
                String playerQq = notBlank(record.getPlayerQq())
                        ? record.getPlayerQq()
                        : nameToQq.get(record.getPlayerName());
                String key = notBlank(playerQq) ? "QQ:" + playerQq : "NAME:" + record.getPlayerName();
                grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(record);
                displayNames.putIfAbsent(key, buildDisplayName(playerQq, record.getPlayerName(), qqToNames));
            }

            List<RankingEntry> ranking = grouped.entrySet().stream()
                    .map(entry -> RankingEntry.builder()
                            .playerKey(entry.getKey())
                            .displayName(displayNames.get(entry.getKey()))
                            .statistics(aggregate(entry.getValue()))
                            .build())
                    .sorted(Comparator
                            .comparing((RankingEntry entry) -> entry.getStatistics().getTotalScore()).reversed()
                            .thenComparing(entry -> entry.getStatistics().getAvgPlacement())
                            .thenComparing(RankingEntry::getDisplayName, Comparator.nullsLast(String::compareTo)))
                    .limit(safeLimit)
                    .collect(Collectors.toList());

            for (int i = 0; i < ranking.size(); i++) {
                ranking.get(i).setRank(i + 1);
            }
            return ranking;
        } catch (Exception e) {
            log.error("查询排行榜异常, start={}, end={}", startTime, endTime, e);
            return List.of();
        }
    }

    private String buildDisplayName(String playerQq, String fallbackName, Map<String, List<String>> qqToNames) {
        if (notBlank(playerQq)) {
            List<String> names = qqToNames.get(playerQq);
            if (names != null && !names.isEmpty()) {
                return names.get(0) + "(" + playerQq + ")";
            }
            return "QQ:" + playerQq;
        }
        return fallbackName;
    }

    private boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
