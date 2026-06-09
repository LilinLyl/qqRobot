package com.qqrobot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GameRecordDO {
    private Long id;
    private String groupId;
    private String playerQq;
    private String playerName;
    private Integer placement;
    private Integer score;
    private String rawChat;
    private String rawHash;
    private LocalDateTime gameTime;
    private LocalDateTime createTime;
}
