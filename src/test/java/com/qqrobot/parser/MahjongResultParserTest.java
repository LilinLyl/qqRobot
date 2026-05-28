package com.qqrobot.parser;

import com.qqrobot.model.GameStartInfo;
import com.qqrobot.model.ParsedGameResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MahjongResultParserTest {

    private RegexMahjongResultParser parser;

    @BeforeEach
    void setUp() {
        parser = new RegexMahjongResultParser();
    }

    @Test
    void testIsEndMessage() {
        assertTrue(parser.isEndMessage("店内对局结束！\n1位 DJ肥宅虾哥 44800"));
        assertFalse(parser.isEndMessage("店内对局开始！"));
        assertFalse(parser.isEndMessage("今日战绩"));
    }

    @Test
    void testIsStartMessage() {
        assertTrue(parser.isStartMessage("店内对局开始！\n【东】舜葫高手。"));
        assertFalse(parser.isStartMessage("店内对局结束！"));
    }

    @Test
    void testParseEndMessage() {
        String msg = "店内对局结束！\n" +
                "1位 DJ肥宅虾哥 44800\n" +
                "2位 光明123456 33000\n" +
                "3位 djTAKA 22500\n" +
                "4位 祖国人 -300";

        ParsedGameResult result = parser.parseEndMessage(msg, "1075341504");

        assertNotNull(result);
        assertEquals(4, result.getPlayers().size());
        assertEquals("1075341504", result.getGroupId());

        // 验证1位
        assertEquals("DJ肥宅虾哥", result.getPlayers().get(0).getPlayerName());
        assertEquals(1, result.getPlayers().get(0).getPlacement());
        assertEquals(44800, result.getPlayers().get(0).getScore());

        // 验证4位负分
        assertEquals("祖国人", result.getPlayers().get(3).getPlayerName());
        assertEquals(4, result.getPlayers().get(3).getPlacement());
        assertEquals(-300, result.getPlayers().get(3).getScore());
    }

    @Test
    void testParseEndMessageWithPlusSign() {
        String msg = "店内对局结束！\n" +
                "1位 RuikozzZ 37000\n" +
                "2位 红茶333 35200\n" +
                "3位 djTAKA 28900\n" +
                "4位 DJMAXSTEROID -1100";

        ParsedGameResult result = parser.parseEndMessage(msg, "1075341504");

        assertEquals(4, result.getPlayers().size());
        assertEquals(37000, result.getPlayers().get(0).getScore());
        assertEquals(-1100, result.getPlayers().get(3).getScore());
    }

    @Test
    void testParseStartMessage() {
        String msg = "店内对局开始！\n" +
                "【东】舜葫高手。（用户）\n" +
                "【南】芒芒（用户）\n" +
                "【西】加藤黄瓜（用户）\n" +
                "【北】Outhere";

        GameStartInfo info = parser.parseStartMessage(msg);

        assertNotNull(info);
        assertEquals(4, info.getSeatPlayers().size());
        assertEquals("舜葫高手。", info.getSeatPlayers().get("东"));
        assertEquals("芒芒", info.getSeatPlayers().get("南"));
        assertEquals("加藤黄瓜", info.getSeatPlayers().get("西"));
        assertEquals("Outhere", info.getSeatPlayers().get("北"));
    }

    @Test
    void testParseStartMessageNoUserSuffix() {
        String msg = "店内对局开始！\n" +
                "【东】djTAKA\n" +
                "【南】光明123456\n" +
                "【西】祖国人\n" +
                "【北】DJ肥宅虾哥";

        GameStartInfo info = parser.parseStartMessage(msg);

        assertEquals(4, info.getSeatPlayers().size());
        assertEquals("djTAKA", info.getSeatPlayers().get("东"));
        assertEquals("DJ肥宅虾哥", info.getSeatPlayers().get("北"));
    }

    @Test
    void testExtractQq() {
        assertEquals("123456", parser.extractQq("[CQ:at,qq=123456]"));
        assertNull(parser.extractQq("普通文本"));
    }
}
