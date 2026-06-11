package com.qqrobot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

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
    /** NapCat OneBot HTTP API地址，用于定时推送和图片消息 */
    private String onebotApiServerHost = "http://127.0.0.1:3000";
    /** NapCat OneBot HTTP API access token，未配置时不携带鉴权头 */
    private String onebotApiToken = "";
    /** 定时日报/周报配置 */
    private Report report = new Report();

    @Data
    public static class Report {
        /** 是否启用定时推送 */
        private boolean enabled = true;
        /** 每日推送cron，默认每天23:55 */
        private String dailyCron = "0 55 23 * * ?";
        /** 每周推送cron，默认每周日23:58 */
        private String weeklyCron = "0 58 23 ? * SUN";
    }
}
