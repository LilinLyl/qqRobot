package com.qqrobot.service;

import com.qqrobot.mapper.GameRecordMapper;
import com.qqrobot.model.GameRecordDO;
import com.qqrobot.model.ParsedGameResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.HexFormat;
import java.util.stream.Collectors;

@Service
public class GameRecordServiceImpl implements GameRecordService {

    private static final Logger log = LoggerFactory.getLogger(GameRecordServiceImpl.class);

    private final GameRecordMapper mapper;
    private final PlayerBindingService playerBindingService;

    public GameRecordServiceImpl(GameRecordMapper mapper, PlayerBindingService playerBindingService) {
        this.mapper = mapper;
        this.playerBindingService = playerBindingService;
    }

    @Override
    @Transactional
    public int saveGameResult(ParsedGameResult result) {
        String rawHash = buildRawHash(result);
        List<GameRecordDO> records = result.getPlayers().stream()
                .map(p -> GameRecordDO.builder()
                        .groupId(result.getGroupId())
                        .playerQq(resolvePlayerQq(p))
                        .playerName(p.getPlayerName())
                        .placement(p.getPlacement())
                        .score(p.getScore())
                        .rawChat(result.getRawChat())
                        .rawHash(rawHash)
                        .gameTime(result.getGameTime())
                        .build())
                .collect(Collectors.toList());

        if (records.isEmpty()) {
            log.warn("无记录可保存");
            return 0;
        }

        int count = mapper.batchInsert(records);
        log.info("已落库 {} 条对局记录, 群号={}, rawHash={}", count, result.getGroupId(), rawHash);
        return count;
    }

    @Override
    public int saveSingleRecord(ParsedGameResult.PlayerResult player, ParsedGameResult context) {
        GameRecordDO record = GameRecordDO.builder()
                .groupId(context.getGroupId())
                .playerQq(resolvePlayerQq(player))
                .playerName(player.getPlayerName())
                .placement(player.getPlacement())
                .score(player.getScore())
                .rawChat(context.getRawChat())
                .rawHash(buildRawHash(context))
                .gameTime(context.getGameTime())
                .build();

        return mapper.insert(record);
    }

    private String resolvePlayerQq(ParsedGameResult.PlayerResult player) {
        if (player.getPlayerQq() != null && !player.getPlayerQq().trim().isEmpty()) {
            return player.getPlayerQq();
        }

        try {
            String boundQq = playerBindingService.findQqByPlayerName(player.getPlayerName());
            return boundQq == null ? "" : boundQq;
        } catch (Exception e) {
            log.warn("根据玩家名补齐QQ失败, playerName={}", player.getPlayerName(), e);
            return "";
        }
    }

    private String buildRawHash(ParsedGameResult result) {
        String source = safe(result.getGroupId()) + "\n" + normalizeRawChat(result.getRawChat());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(source.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("生成对局hash失败", e);
        }
    }

    private String normalizeRawChat(String rawChat) {
        return safe(rawChat).replace("\r\n", "\n").trim();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
