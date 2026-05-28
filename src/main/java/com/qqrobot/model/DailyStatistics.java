package com.qqrobot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyStatistics {
    /** 总对局数 */
    private int totalGames;
    /** 1位次数 */
    private int firstCount;
    /** 2位次数 */
    private int secondCount;
    /** 3位次数 */
    private int thirdCount;
    /** 4位次数 */
    private int fourthCount;
    /** 一位率 0.0 ~ 1.0 */
    private double firstRate;
    /** 平均顺位 */
    private double avgPlacement;
    /** 总得点 */
    private int totalScore;
    /** 平均得点 */
    private double avgScore;
    /** 最高得点 */
    private int maxScore;
    /** 最低得点 */
    private int minScore;

    public static DailyStatistics empty() {
        return DailyStatistics.builder().build();
    }
}
