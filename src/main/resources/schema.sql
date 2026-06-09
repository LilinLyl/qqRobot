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
    raw_hash    VARCHAR(64)  DEFAULT NULL COMMENT '原始消息hash，用于防重复',
    game_time   DATETIME     NOT NULL COMMENT '对局时间',
    create_time DATETIME     DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_player_time (player_qq, game_time),
    INDEX idx_group_time (group_id, game_time),
    UNIQUE KEY uk_raw_hash_player (raw_hash, player_name, placement)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS t_player_binding (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT,
    player_qq   VARCHAR(32)  NOT NULL COMMENT '绑定用户QQ号',
    player_name VARCHAR(64)  NOT NULL COMMENT '对局播报中的玩家名或别名',
    create_time DATETIME     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_player_name (player_name),
    UNIQUE KEY uk_player_qq_name (player_qq, player_name),
    INDEX idx_player_qq (player_qq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE t_game_record ADD COLUMN raw_hash VARCHAR(64) DEFAULT NULL COMMENT '原始消息hash，用于防重复';
ALTER TABLE t_game_record ADD UNIQUE KEY uk_raw_hash_player (raw_hash, player_name, placement);
