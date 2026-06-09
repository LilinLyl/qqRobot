package com.qqrobot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankingEntry {
    private int rank;
    private String playerKey;
    private String displayName;
    private DailyStatistics statistics;
}
