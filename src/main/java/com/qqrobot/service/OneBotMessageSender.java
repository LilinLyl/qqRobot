package com.qqrobot.service;

import com.qqrobot.config.AppConfig;
import com.qqrobot.util.MessageSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class OneBotMessageSender {

    private static final Logger log = LoggerFactory.getLogger(OneBotMessageSender.class);

    private final AppConfig config;
    private final RestTemplate restTemplate;

    private static final int CONNECT_TIMEOUT_MILLIS = 3000;
    private static final int READ_TIMEOUT_MILLIS = 10000;

    public OneBotMessageSender(AppConfig config) {
        this.config = config;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
        requestFactory.setReadTimeout(READ_TIMEOUT_MILLIS);
        this.restTemplate = new RestTemplate(requestFactory);
    }

    public boolean sendGroupText(String groupId, String message) {
        if (isBlank(groupId) || isBlank(message)) {
            log.warn("群消息发送参数为空, groupId={}", groupId);
            return false;
        }

        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("group_id", groupId);
            body.put("message", MessageSanitizer.sanitize(message));
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            String token = config.getOnebotApiToken();
            if (token != null && !token.trim().isEmpty()) {
                headers.setBearerAuth(token.trim());
            }
            restTemplate.postForObject(apiUrl("/send_group_msg"), new HttpEntity<>(body, headers), String.class);
            return true;
        } catch (RestClientException e) {
            log.error("发送群文本消息失败, groupId={}, apiHost={}", groupId, config.getOnebotApiServerHost(), e);
            return false;
        } catch (Exception e) {
            log.error("发送群文本消息异常, groupId={}", groupId, e);
            return false;
        }
    }

    public boolean sendGroupImage(String groupId, Path imagePath) {
        if (imagePath == null) {
            log.warn("群图片发送路径为空, groupId={}", groupId);
            return false;
        }
        String cqImage = "[CQ:image,file=" + imagePath.toUri() + "]";
        return sendGroupText(groupId, cqImage);
    }

    private String apiUrl(String path) {
        String host = config.getOnebotApiServerHost();
        if (host.endsWith("/")) {
            return host.substring(0, host.length() - 1) + path;
        }
        return host + path;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
