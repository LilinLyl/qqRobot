package com.qqrobot.mapper;

import com.qqrobot.model.GameRecordDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface GameRecordMapper {

    int insert(GameRecordDO record);

    int batchInsert(@Param("records") List<GameRecordDO> records);

    /** 按玩家QQ + 日期范围查询 */
    List<GameRecordDO> selectByPlayerAndDate(
            @Param("playerQq") String playerQq,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    /** 统计某玩家今天的各顺位次数、总得点等原始数据 */
    List<GameRecordDO> selectTodayByPlayer(
            @Param("playerQq") String playerQq,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );
    /** 按玩家名 + 日期范围查询 (查询xxx命令) */
    List<GameRecordDO> selectTodayByPlayerName(
            @Param("playerName") String playerName,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );
}
