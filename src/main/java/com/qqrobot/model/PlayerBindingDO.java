package com.qqrobot.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlayerBindingDO {
    private Long id;
    private String playerQq;
    private String playerName;
    private LocalDateTime createTime;
}
