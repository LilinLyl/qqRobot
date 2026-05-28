package com.qqrobot.parser;

import com.qqrobot.model.GameStartInfo;
import com.qqrobot.model.ParsedGameResult;

/**
 * 对局消息解析器接口 - 方便后续替换为AI/NLP解析
 */
public interface MahjongResultParser {

    /** 解析"店内对局结束"消息，提取各玩家顺位和得点 */
    ParsedGameResult parseEndMessage(String rawMessage, String groupId);

    /** 解析"店内对局开始"消息，提取各风位玩家名 */
    GameStartInfo parseStartMessage(String rawMessage);

    /** 判断是否为对局结束消息 */
    boolean isEndMessage(String rawMessage);

    /** 判断是否为对局开始消息 */
    boolean isStartMessage(String rawMessage);
}
