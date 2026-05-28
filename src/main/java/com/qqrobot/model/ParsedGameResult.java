package com.qqrobot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParsedGameResult {
    /** 原始消息文本 */
    private String rawChat;
    /** 消息所在群号 */
    private String groupId;
    /** 对局时间 */
    private LocalDateTime gameTime;
    /** 每位玩家的结算数据 */
    private List<PlayerResult> players;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlayerResult {
        private String playerName;
        private String playerQq;
        private Integer placement;
        private Integer score;
    }
}
