package com.qqrobot.service;

import com.qqrobot.mapper.GameRecordMapper;
import com.qqrobot.model.GameRecordDO;
import com.qqrobot.model.ParsedGameResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class GameRecordServiceImpl implements GameRecordService {

    private static final Logger log = LoggerFactory.getLogger(GameRecordServiceImpl.class);

    private final GameRecordMapper mapper;

    public GameRecordServiceImpl(GameRecordMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public int saveGameResult(ParsedGameResult result) {
        List<GameRecordDO> records = result.getPlayers().stream()
                .map(p -> GameRecordDO.builder()
                        .groupId(result.getGroupId())
                        .playerQq(p.getPlayerQq() != null ? p.getPlayerQq() : "")
                        .playerName(p.getPlayerName())
                        .placement(p.getPlacement())
                        .score(p.getScore())
                        .rawChat(result.getRawChat())
                        .gameTime(result.getGameTime())
                        .build())
                .collect(Collectors.toList());

        if (records.isEmpty()) {
            log.warn("无记录可保存");
            return 0;
        }

        int count = mapper.batchInsert(records);
        log.info("已落库 {} 条对局记录, 群号={}", count, result.getGroupId());
        return count;
    }

    @Override
    public int saveSingleRecord(ParsedGameResult.PlayerResult player, ParsedGameResult context) {
        GameRecordDO record = GameRecordDO.builder()
                .groupId(context.getGroupId())
                .playerQq(player.getPlayerQq() != null ? player.getPlayerQq() : "")
                .playerName(player.getPlayerName())
                .placement(player.getPlacement())
                .score(player.getScore())
                .rawChat(context.getRawChat())
                .gameTime(context.getGameTime())
                .build();

        return mapper.insert(record);
    }
}
