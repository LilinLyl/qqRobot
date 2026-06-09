package com.qqrobot.service;

import com.qqrobot.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class ScheduledReportService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledReportService.class);

    private final AppConfig config;
    private final ReportMessageService reportMessageService;
    private final OneBotMessageSender oneBotMessageSender;

    public ScheduledReportService(AppConfig config,
                                  ReportMessageService reportMessageService,
                                  OneBotMessageSender oneBotMessageSender) {
        this.config = config;
        this.reportMessageService = reportMessageService;
        this.oneBotMessageSender = oneBotMessageSender;
    }

    @Scheduled(cron = "${app.report.daily-cron}", zone = "Asia/Shanghai")
    public void pushDailyReport() {
        if (!config.getReport().isEnabled()) {
            return;
        }

        try {
            String message = reportMessageService.buildDailyReport();
            boolean sent = oneBotMessageSender.sendGroupText(config.getServiceGroupId(), message);
            log.info("定时日报推送完成, sent={}", sent);
        } catch (Exception e) {
            log.error("定时日报推送异常", e);
        }
    }

    @Scheduled(cron = "${app.report.weekly-cron}", zone = "Asia/Shanghai")
    public void pushWeeklyReport() {
        if (!config.getReport().isEnabled()) {
            return;
        }

        try {
            String message = reportMessageService.buildWeeklyReport();
            boolean sent = oneBotMessageSender.sendGroupText(config.getServiceGroupId(), message);
            log.info("定时周报推送完成, sent={}", sent);
        } catch (Exception e) {
            log.error("定时周报推送异常", e);
        }
    }
}
