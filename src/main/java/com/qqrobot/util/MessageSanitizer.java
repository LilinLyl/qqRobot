package com.qqrobot.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 出站消息净化工具。
 *
 * <p>QQ 服务端的内容审核/风控会拦截一些机器人生成的回复，最典型的是连续重复的
 * 装饰性分隔符（例如长串的全角横线 {@code ━━━━━━━━━━━━━━}）以及零宽/方向控制字符，
 * 命中后整条消息会被静默丢弃，甚至导致账号被风控。
 *
 * <p>这里统一在出站出口做净化：把过长的重复装饰字符折叠成安全长度，并移除不可见字符。
 * 由于命令回复（{@code event.replyAsync}）与定时推送/图片（{@code OneBotMessageSender}）
 * 走不同的发送路径，两条出口都需要调用本方法。
 */
public final class MessageSanitizer {

    /** 连续 4 个及以上、同一个装饰性字符组成的分隔串。 */
    private static final Pattern REPEATED_DECORATION =
            Pattern.compile("([━─＝=*·•—_~＿﹉﹎\\-]{1})\\1{3,}");

    /** 零宽字符、方向控制字符与 BOM（保留正常的换行、制表符）。 */
    private static final Pattern INVISIBLE =
            Pattern.compile("[\\u200B-\\u200F\\u202A-\\u202E\\u2060\\uFEFF]");

    /** 折叠后保留的安全分隔线长度。 */
    private static final int SAFE_DIVIDER_LENGTH = 3;

    private MessageSanitizer() {
    }

    /**
     * 净化出站文本。空值原样返回，便于在调用点直接包裹。
     */
    public static String sanitize(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        String cleaned = INVISIBLE.matcher(message).replaceAll("");
        cleaned = collapseRepeatedDecoration(cleaned);
        return cleaned;
    }

    private static String collapseRepeatedDecoration(String text) {
        Matcher matcher = REPEATED_DECORATION.matcher(text);
        StringBuilder result = new StringBuilder(text.length());
        while (matcher.find()) {
            String unit = matcher.group(1);
            StringBuilder safe = new StringBuilder(SAFE_DIVIDER_LENGTH);
            for (int i = 0; i < SAFE_DIVIDER_LENGTH; i++) {
                safe.append(unit);
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(safe.toString()));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
