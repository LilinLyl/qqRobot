package com.qqrobot.service;

import com.qqrobot.mapper.PlayerBindingMapper;
import com.qqrobot.model.BindingResult;
import com.qqrobot.model.PlayerBindingDO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class PlayerBindingServiceImpl implements PlayerBindingService {

    private static final Logger log = LoggerFactory.getLogger(PlayerBindingServiceImpl.class);

    private final PlayerBindingMapper mapper;

    public PlayerBindingServiceImpl(PlayerBindingMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public BindingResult bindPlayerName(String playerQq, String playerName) {
        String normalizedName = normalizeName(playerName);
        if (isBlank(playerQq) || isBlank(normalizedName)) {
            return BindingResult.fail("格式错误: /绑定 玩家名");
        }

        try {
            PlayerBindingDO existing = mapper.selectByPlayerName(normalizedName);
            if (existing != null) {
                if (Objects.equals(existing.getPlayerQq(), playerQq)) {
                    return BindingResult.success("你已经绑定过玩家名: " + normalizedName);
                }
                return BindingResult.fail("玩家名已被其他QQ绑定: " + normalizedName);
            }

            PlayerBindingDO binding = PlayerBindingDO.builder()
                    .playerQq(playerQq)
                    .playerName(normalizedName)
                    .build();
            int count = mapper.insertIgnore(binding);
            if (count > 0) {
                return BindingResult.success("绑定成功: " + normalizedName);
            }
            return BindingResult.fail("绑定失败，请稍后重试");
        } catch (Exception e) {
            log.error("绑定玩家名异常, playerQq={}, playerName={}", playerQq, normalizedName, e);
            return BindingResult.fail("绑定失败，数据库暂时不可用");
        }
    }

    @Override
    @Transactional
    public BindingResult unbindPlayerName(String playerQq, String playerName) {
        String normalizedName = normalizeName(playerName);
        if (isBlank(playerQq) || isBlank(normalizedName)) {
            return BindingResult.fail("格式错误: /解绑 玩家名");
        }

        try {
            int count = mapper.deleteByQqAndName(playerQq, normalizedName);
            if (count > 0) {
                return BindingResult.success("解绑成功: " + normalizedName);
            }
            return BindingResult.fail("没有找到你的绑定: " + normalizedName);
        } catch (Exception e) {
            log.error("解绑玩家名异常, playerQq={}, playerName={}", playerQq, normalizedName, e);
            return BindingResult.fail("解绑失败，数据库暂时不可用");
        }
    }

    @Override
    @Transactional
    public BindingResult unbindAll(String playerQq) {
        if (isBlank(playerQq)) {
            return BindingResult.fail("无法识别当前QQ");
        }

        try {
            int count = mapper.deleteByQq(playerQq);
            return BindingResult.success("已清理绑定数量: " + count);
        } catch (Exception e) {
            log.error("清理全部绑定异常, playerQq={}", playerQq, e);
            return BindingResult.fail("清理绑定失败，数据库暂时不可用");
        }
    }

    @Override
    public List<String> getBoundPlayerNames(String playerQq) {
        if (isBlank(playerQq)) {
            return List.of();
        }

        try {
            return mapper.selectByQq(playerQq).stream()
                    .map(PlayerBindingDO::getPlayerName)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("查询绑定列表异常, playerQq={}", playerQq, e);
            return List.of();
        }
    }

    @Override
    public String findQqByPlayerName(String playerName) {
        String normalizedName = normalizeName(playerName);
        if (isBlank(normalizedName)) {
            return null;
        }

        try {
            PlayerBindingDO binding = mapper.selectByPlayerName(normalizedName);
            return binding == null ? null : binding.getPlayerQq();
        } catch (Exception e) {
            log.error("按玩家名查询绑定异常, playerName={}", normalizedName, e);
            return null;
        }
    }

    @Override
    public List<PlayerBindingDO> getAllBindings() {
        try {
            return mapper.selectAll();
        } catch (Exception e) {
            log.error("查询全部绑定异常", e);
            return List.of();
        }
    }

    @Override
    public Map<String, String> getNameToQqMap() {
        return getAllBindings().stream()
                .collect(Collectors.toMap(
                        PlayerBindingDO::getPlayerName,
                        PlayerBindingDO::getPlayerQq,
                        (left, right) -> left
                ));
    }

    private String normalizeName(String playerName) {
        return playerName == null ? "" : playerName.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
