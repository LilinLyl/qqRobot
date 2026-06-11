package com.qqrobot.service;

import com.qqrobot.model.DailyStatistics;
import com.qqrobot.model.GameRecordDO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class StatCardService {

    private static final Logger log = LoggerFactory.getLogger(StatCardService.class);
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    public Path generateCard(String title, String label, DailyStatistics stats, List<GameRecordDO> recentRecords) {
        int recentCount = recentRecords == null ? 0 : Math.min(recentRecords.size(), 8);
        int width = 900;
        int height = 560 + recentCount * 34;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);

        Graphics2D g = image.createGraphics();
        try {
            render(g, width, height, title, label, stats, recentRecords, recentCount);
            Path outputDir = resolveOutputDir();
            Files.createDirectories(outputDir);
            Path output = outputDir.resolve("stat-card-" + System.currentTimeMillis() + ".png");
            ImageIO.write(image, "png", output.toFile());
            return output;
        } catch (IOException e) {
            log.error("战绩卡图片写入失败", e);
            throw new IllegalStateException("战绩卡图片写入失败", e);
        } catch (Exception e) {
            log.error("战绩卡生成异常", e);
            throw new IllegalStateException("战绩卡生成异常", e);
        } finally {
            g.dispose();
        }
    }

    /**
     * 启动器启动后端时会传 -Dqqrobot.runtime.dir 指向用户数据目录，
     * 优先把战绩卡写到该目录下，避免散落在工作目录的 target 里。
     */
    private Path resolveOutputDir() {
        String runtimeDir = System.getProperty("qqrobot.runtime.dir");
        if (runtimeDir != null && !runtimeDir.trim().isEmpty()) {
            return Paths.get(runtimeDir.trim(), "stat-cards").toAbsolutePath().normalize();
        }
        return Paths.get("target", "stat-cards").toAbsolutePath().normalize();
    }

    private void render(Graphics2D g,
                        int width,
                        int height,
                        String title,
                        String label,
                        DailyStatistics stats,
                        List<GameRecordDO> recentRecords,
                        int recentCount) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color background = new Color(250, 251, 252);
        Color ink = new Color(31, 41, 55);
        Color muted = new Color(107, 114, 128);
        Color accent = new Color(18, 122, 113);
        Color line = new Color(220, 226, 232);

        g.setColor(background);
        g.fillRect(0, 0, width, height);

        g.setColor(accent);
        g.fillRect(0, 0, width, 12);

        g.setColor(ink);
        g.setFont(font(Font.BOLD, 36));
        g.drawString(title, 44, 76);

        g.setColor(muted);
        g.setFont(font(Font.PLAIN, 20));
        g.drawString(label, 46, 112);

        int top = 154;
        drawMetric(g, "总局数", String.valueOf(stats.getTotalGames()), 48, top, accent);
        drawMetric(g, "总得点", String.valueOf(stats.getTotalScore()), 264, top, accent);
        drawMetric(g, "平均顺位", format(stats.getAvgPlacement()), 480, top, accent);
        drawMetric(g, "一位率", format(stats.getFirstRate() * 100) + "%", 696, top, accent);

        int barTop = 286;
        g.setColor(ink);
        g.setFont(font(Font.BOLD, 24));
        g.drawString("顺位分布", 48, barTop);
        drawPlacementBar(g, 48, barTop + 28, 804, 34, stats);

        int detailTop = barTop + 112;
        g.setColor(ink);
        g.setFont(font(Font.BOLD, 24));
        g.drawString("得点概览", 48, detailTop);

        g.setFont(font(Font.PLAIN, 22));
        g.setColor(muted);
        g.drawString("平均得点 " + format(stats.getAvgScore()), 48, detailTop + 44);
        g.drawString("最高得点 " + stats.getMaxScore(), 300, detailTop + 44);
        g.drawString("最低得点 " + stats.getMinScore(), 552, detailTop + 44);

        if (recentCount > 0) {
            int recentTop = detailTop + 104;
            g.setColor(ink);
            g.setFont(font(Font.BOLD, 24));
            g.drawString("最近记录", 48, recentTop);
            g.setFont(font(Font.PLAIN, 20));
            for (int i = 0; i < recentCount; i++) {
                GameRecordDO record = recentRecords.get(i);
                int y = recentTop + 42 + i * 34;
                g.setColor(line);
                g.drawLine(48, y - 24, 852, y - 24);
                g.setColor(ink);
                String row = String.format(Locale.ROOT,
                        "%s  %d位  %d  %s",
                        record.getGameTime() == null ? "--" : record.getGameTime().format(TIME_FORMATTER),
                        record.getPlacement(),
                        record.getScore(),
                        record.getPlayerName());
                g.drawString(fitText(g, row, 790), 56, y);
            }
        }
    }

    private void drawMetric(Graphics2D g, String name, String value, int x, int y, Color accent) {
        g.setColor(new Color(255, 255, 255));
        g.fillRoundRect(x, y, 172, 96, 8, 8);
        g.setColor(new Color(220, 226, 232));
        g.drawRoundRect(x, y, 172, 96, 8, 8);
        g.setColor(new Color(107, 114, 128));
        g.setFont(font(Font.PLAIN, 18));
        g.drawString(name, x + 18, y + 30);
        g.setColor(accent);
        g.setFont(font(Font.BOLD, 30));
        g.drawString(fitText(g, value, 136), x + 18, y + 72);
    }

    private void drawPlacementBar(Graphics2D g, int x, int y, int width, int height, DailyStatistics stats) {
        int total = Math.max(stats.getTotalGames(), 1);
        int[] counts = {stats.getFirstCount(), stats.getSecondCount(), stats.getThirdCount(), stats.getFourthCount()};
        Color[] colors = {
                new Color(18, 122, 113),
                new Color(37, 99, 235),
                new Color(202, 138, 4),
                new Color(220, 38, 38)
        };

        int currentX = x;
        for (int i = 0; i < counts.length; i++) {
            int segmentWidth = i == counts.length - 1 ? x + width - currentX : Math.round(width * counts[i] / (float) total);
            g.setColor(colors[i]);
            g.fillRect(currentX, y, segmentWidth, height);
            currentX += segmentWidth;
        }

        g.setStroke(new BasicStroke(1.5f));
        g.setColor(new Color(31, 41, 55));
        g.drawRect(x, y, width, height);

        g.setFont(font(Font.PLAIN, 20));
        g.setColor(new Color(31, 41, 55));
        g.drawString("1位 " + counts[0], x, y + 70);
        g.drawString("2位 " + counts[1], x + 202, y + 70);
        g.drawString("3位 " + counts[2], x + 404, y + 70);
        g.drawString("4位 " + counts[3], x + 606, y + 70);
    }

    private String fitText(Graphics2D g, String text, int maxWidth) {
        FontMetrics metrics = g.getFontMetrics();
        if (metrics.stringWidth(text) <= maxWidth) {
            return text;
        }

        String ellipsis = "...";
        int end = text.length();
        while (end > 0 && metrics.stringWidth(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return end <= 0 ? ellipsis : text.substring(0, end) + ellipsis;
    }

    private Font font(int style, int size) {
        return new Font("Microsoft YaHei", style, size);
    }

    private String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
