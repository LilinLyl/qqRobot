package com.qqrobot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GameStartInfo {
    /** 风位 -> 玩家名 (东/南/西/北) */
    private Map<String, String> seatPlayers;
    /** 原始消息文本 */
    private String rawText;

    public static GameStartInfo empty() {
        GameStartInfo info = new GameStartInfo();
        info.seatPlayers = new LinkedHashMap<>();
        return info;
    }
}
