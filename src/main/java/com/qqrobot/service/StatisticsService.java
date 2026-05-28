package com.qqrobot.service;

import com.qqrobot.model.DailyStatistics;

public interface StatisticsService {

    /** 查询某玩家今日战绩统计 */
    DailyStatistics getTodayStatistics(String playerQq);

    /** 按玩家名查询今日战绩统计 */
    DailyStatistics getTodayStatisticsByName(String playerName);
}
