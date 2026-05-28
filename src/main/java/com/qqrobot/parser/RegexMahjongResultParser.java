package com.qqrobot.parser;

import com.qqrobot.model.GameStartInfo;
import com.qqrobot.model.ParsedGameResult;
import com.qqrobot.model.ParsedGameResult.PlayerResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RegexMahjongResultParser implements MahjongResultParser {

    private static final Logger log = LoggerFactory.getLogger(RegexMahjongResultParser.class);

    // "店内对局结束！" 消息体
    private static final String END_FLAG = "店内对局结束";

    // "店内对局开始！" 消息体
    private static final String START_FLAG = "店内对局开始";

    // 匹配结束消息每行: 1位 DJ肥宅虾哥 44800
    // 支持: 正分(44800, +44800), 负分(-300), 无符号
    private static final Pattern END_LINE = Pattern.compile(
            "(\\d)位\\s+(.+?)\\s+([+-]?\\d+)"
    );

    // 匹配开始消息每行: 【东】舜葫高手。（用户） 或 【东】舜葫高手。
    private static final Pattern START_LINE = Pattern.compile(
            "【(\\S)】(.+?)(?:（用户）)?\\s*$", Pattern.MULTILINE
    );

    // 提取CQ码中的QQ号 [CQ:at,qq=123456]
    private static final Pattern CQ_AT = Pattern.compile("\\[CQ:at,qq=(\\d+)]");

    @Override
    public ParsedGameResult parseEndMessage(String rawMessage, String groupId) {
        List<PlayerResult> players = new ArrayList<>();
        Matcher m = END_LINE.matcher(rawMessage);

        while (m.find()) {
            int placement = Integer.parseInt(m.group(1));
            String name = m.group(2).trim();
            int score = Integer.parseInt(m.group(3));

            PlayerResult pr = PlayerResult.builder()
                    .playerName(name)
                    .placement(placement)
                    .score(score)
                    .build();
            players.add(pr);
        }

        if (players.size() != 4) {
            log.warn("解析对局结束消息未得到4位玩家，实际: {}，原始消息: {}", players.size(), rawMessage);
        }

        return ParsedGameResult.builder()
                .rawChat(rawMessage)
                .groupId(groupId)
                .gameTime(LocalDateTime.now())
                .players(players)
                .build();
    }

    @Override
    public GameStartInfo parseStartMessage(String rawMessage) {
        Map<String, String> seatMap = new LinkedHashMap<>();
        Matcher m = START_LINE.matcher(rawMessage);

        while (m.find()) {
            String wind = m.group(1);
            String name = m.group(2).trim();
            seatMap.put(wind, name);
        }

        return GameStartInfo.builder()
                .seatPlayers(seatMap)
                .rawText(rawMessage)
                .build();
    }

    @Override
    public boolean isEndMessage(String rawMessage) {
        return rawMessage != null && rawMessage.contains(END_FLAG);
    }

    @Override
    public boolean isStartMessage(String rawMessage) {
        return rawMessage != null && rawMessage.contains(START_FLAG);
    }

    /** 从CQ at码中提取QQ号 */
    public String extractQq(String text) {
        if (text == null) return null;
        Matcher m = CQ_AT.matcher(text);
        return m.find() ? m.group(1) : null;
    }
}
