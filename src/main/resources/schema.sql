CREATE DATABASE IF NOT EXISTS qq_robot DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE qq_robot;

CREATE TABLE IF NOT EXISTS t_game_record (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT,
    group_id    VARCHAR(32)  NOT NULL COMMENT '源群号',
    player_qq   VARCHAR(32)  NOT NULL COMMENT '玩家QQ号',
    player_name VARCHAR(64)  DEFAULT '' COMMENT '玩家昵称',
    placement   TINYINT      NOT NULL COMMENT '顺位1-4',
    score       INT          NOT NULL COMMENT '得点',
    raw_chat    TEXT         COMMENT '原始消息用于调试',
    game_time   DATETIME     NOT NULL COMMENT '对局时间',
    create_time DATETIME     DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_player_time (player_qq, game_time),
    INDEX idx_group_time (group_id, game_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
