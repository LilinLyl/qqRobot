package com.qqrobot.listener;

import com.qqrobot.config.AppConfig;
import com.qqrobot.model.ParsedGameResult;
import com.qqrobot.parser.MahjongResultParser;
import com.qqrobot.service.GameRecordService;
import love.forte.simbot.quantcat.common.annotations.Listener;
import love.forte.simbot.component.onebot.v11.core.event.message.OneBotGroupMessageEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * hyw群数据采集 - 只监听目标bot的半庄结束消息并落库，不回复任何内容
 */
@Component
public class HywGroupListener {

    private static final Logger log = LoggerFactory.getLogger(HywGroupListener.class);

    private final AppConfig config;
    private final MahjongResultParser parser;
    private final GameRecordService gameRecordService;

    public HywGroupListener(AppConfig config, MahjongResultParser parser, GameRecordService gameRecordService) {
        this.config = config;
        this.parser = parser;
        this.gameRecordService = gameRecordService;
    }

    @Listener
    public void onGroupMessage(OneBotGroupMessageEvent event) {
        try {
            String groupId = event.getGroupId().toString();
            String senderId = event.getAuthorId().toString();
            String message = event.getMessageContent().getPlainText();

            // 三层过滤
            if (!config.getSourceGroupId().equals(groupId)) return;
            if (!config.getTargetBotQq().equals(senderId)) return;
            if (!parser.isEndMessage(message)) return;

            log.info("检测到hyw群对局结束消息, groupId={}, senderId={}", groupId, senderId);

            ParsedGameResult result = parser.parseEndMessage(message, groupId);
            if (result.getPlayers().isEmpty()) {
                log.warn("解析结果为空, 原始消息: {}", message);
                return;
            }

            int count = gameRecordService.saveGameResult(result);
            if (count == 0) {
                log.info("对局消息已存在或未插入新记录");
            } else {
                log.info("已落库 {} 条玩家记录", count);
            }

        } catch (Exception e) {
            log.error("hyw群消息处理异常", e);
        }
    }
}
