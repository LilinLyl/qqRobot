package com.qqrobot.mapper;

import com.qqrobot.model.PlayerBindingDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PlayerBindingMapper {

    int insertIgnore(PlayerBindingDO binding);

    int deleteByQqAndName(@Param("playerQq") String playerQq, @Param("playerName") String playerName);

    int deleteByQq(@Param("playerQq") String playerQq);

    PlayerBindingDO selectByPlayerName(@Param("playerName") String playerName);

    List<PlayerBindingDO> selectByQq(@Param("playerQq") String playerQq);

    List<PlayerBindingDO> selectAll();
}
