package com.qqrobot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppConfig {
    /** hyw群号（数据源群） */
    private String sourceGroupId;
    /** 小群号（服务群） */
    private String serviceGroupId;
    /** hyw群播报机器人的QQ号 */
    private String targetBotQq;
    /** 机器人自己的QQ号（跳过自己的消息防止自回复） */
    private String botQq;
}
