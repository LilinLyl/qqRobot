package com.qqrobot.service;

import com.qqrobot.model.DailyStatistics;
import com.qqrobot.model.GameRecordDO;
import com.qqrobot.model.RankingEntry;

import java.time.LocalDate;
import java.util.List;

public interface StatisticsService {

    /** 查询某玩家今日战绩统计 */
    DailyStatistics getTodayStatistics(String playerQq);

    /** 按玩家名查询今日战绩统计 */
    DailyStatistics getTodayStatisticsByName(String playerName);

    /** 查询某玩家指定日期的战绩统计 */
    DailyStatistics getStatisticsByDate(String playerQq, LocalDate date);

    /** 按玩家名查询指定日期的战绩统计 */
    DailyStatistics getStatisticsByNameAndDate(String playerName, LocalDate date);

    /** 查询某玩家指定日期区间的战绩统计，endDateExclusive为开区间 */
    DailyStatistics getStatisticsByDateRange(String playerQq, LocalDate startDate, LocalDate endDateExclusive);

    /** 按玩家名查询指定日期区间的战绩统计，endDateExclusive为开区间 */
    DailyStatistics getStatisticsByNameAndDateRange(String playerName, LocalDate startDate, LocalDate endDateExclusive);

    /** 查询某玩家最近N条记录 */
    List<GameRecordDO> getRecentRecords(String playerQq, int limit);

    /** 查询指定日期区间排行榜，endDateExclusive为开区间 */
    List<RankingEntry> getRanking(LocalDate startDate, LocalDate endDateExclusive, int limit);
}
