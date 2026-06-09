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
            @Param("playerNames") List<String> playerNames,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    /** 按玩家名 + 日期范围查询 */
    List<GameRecordDO> selectByPlayerNameAndDate(
            @Param("playerName") String playerName,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    /** 查询某玩家最近N条记录 */
    List<GameRecordDO> selectRecentByPlayer(
            @Param("playerQq") String playerQq,
            @Param("playerNames") List<String> playerNames,
            @Param("limit") int limit
    );

    /** 查询日期范围内全部记录，用于排行榜 */
    List<GameRecordDO> selectByDateRange(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );
}
