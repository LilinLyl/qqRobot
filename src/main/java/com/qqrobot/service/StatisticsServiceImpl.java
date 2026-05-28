package com.qqrobot.service;

import com.qqrobot.mapper.GameRecordMapper;
import com.qqrobot.model.DailyStatistics;
import com.qqrobot.model.GameRecordDO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.IntSummaryStatistics;
import java.util.List;

@Service
public class StatisticsServiceImpl implements StatisticsService {

    private static final Logger log = LoggerFactory.getLogger(StatisticsServiceImpl.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final GameRecordMapper mapper;

    public StatisticsServiceImpl(GameRecordMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public DailyStatistics getTodayStatisticsByName(String playerName) {
        LocalDate today = LocalDate.now(ZONE);
        LocalDateTime startOfDay = LocalDateTime.of(today, LocalTime.MIN);
        LocalDateTime endOfDay = LocalDateTime.of(today.plusDays(1), LocalTime.MIN);

        log.info("按名查询: playerName='{}', start={}, end={}", playerName, startOfDay, endOfDay);

        List<GameRecordDO> records = mapper.selectTodayByPlayerName(playerName, startOfDay, endOfDay);

        log.info("按名查询结果: {} 条记录", records.size());
        for (GameRecordDO r : records) {
            log.info("  record: name={}, placement={}, score={}, time={}", r.getPlayerName(), r.getPlacement(), r.getScore(), r.getGameTime());
        }

        if (records.isEmpty()) {
            return DailyStatistics.empty();
        }

        return aggregate(records);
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
        LocalDate today = LocalDate.now(ZONE);
        LocalDateTime startOfDay = LocalDateTime.of(today, LocalTime.MIN);
        LocalDateTime endOfDay = LocalDateTime.of(today.plusDays(1), LocalTime.MIN);

        log.info("按QQ查询: playerQq='{}', start={}, end={}", playerQq, startOfDay, endOfDay);

        List<GameRecordDO> records = mapper.selectTodayByPlayer(playerQq, startOfDay, endOfDay);

        log.info("按QQ查询结果: {} 条记录", records.size());

        if (records.isEmpty()) {
            return DailyStatistics.empty();
        }

        return aggregate(records);
    }
}
