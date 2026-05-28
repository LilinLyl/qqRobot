# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

QQ 日麻战绩机器人 — a QQ bot that auto-collects Riichi Mahjong game results from one group and serves daily statistics queries in another. Built on **simbot v4 + Spring Boot 3.3.5 + MyBatis 3 + MySQL**, targeting **Java 21**.

External dependency: **NapCatQQ** running OneBot v11 protocol (HTTP on port 3000, WebSocket on port 3001). The bot connects to NapCat via forward WebSocket — simbot acts as WS client, NapCat is WS server.

## Build & Test

```bash
# Build (Maven wrapper)
./mvnw clean package -DskipTests

# Run all tests
./mvnw test

# Run a single test class
./mvnw test -Dtest=MahjongResultParserTest

# Run the app
./mvnw spring-boot:run
```

## Architecture: Two-Group Data Pipeline

```
[hyw群: source bot posts game results]
       │
       ▼
  HywGroupListener  ──parse──▶  RegexMahjongResultParser  ──save──▶  GameRecordService  ──▶  MySQL t_game_record
  (listen-only,                                                    (batch insert)
   never replies)
       
       
[小群: user sends "今日战绩"]
       │
       ▼
  ServiceGroupListener  ──query──▶  StatisticsService  ──▶  GameRecordMapper  ──▶  MySQL
  (replies with              (aggregates: counts, rates,
   formatted stats)            averages, max/min)
```

**Key design rule**: `HywGroupListener` only listens/parses/saves — it must never reply in the source group. `ServiceGroupListener` handles all user-facing interaction.

## Core Components

- **Listener** (`listener/`) — Two `@Listener`-annotated components receiving `OneBotGroupMessageEvent`. Each applies group-id + sender-id filters, then delegates to the appropriate service.
- **Parser** (`parser/`) — `MahjongResultParser` interface with `RegexMahjongResultParser` as the only implementation. Parses "店内对局结束" messages (placement + score per player) and "店内对局开始" messages (wind-seat assignments). Regex patterns are in `RegexMahjongResultParser.java` and must match the actual bot message format. `OcrImageParser` is a stub (not wired up; requires Tesseract installation + Tess4J dependency uncomment).
- **Service** (`service/`) — `GameRecordService` batch-inserts parsed results via MyBatis. `StatisticsService` queries today's records and computes aggregates (first-rate, avg placement, total/avg/max/min score, placement distribution). `totalGames` is `records.size() / 4` (4 players per game).
- **Mapper** (`mapper/`) — `GameRecordMapper` with XML in `resources/mybatis/GameRecordMapper.xml`. Two select methods (`selectByPlayerAndDate`, `selectTodayByPlayer`) are currently identical in SQL — both filter by `player_qq` + date range.
- **Config** (`config/AppConfig`) — `@ConfigurationProperties(prefix = "app")` mapping group IDs, target bot QQ, and self bot QQ from `application.yml`.

## Configuration (application.yml)

User-specific settings under `app.*`:
- `app.source-group-id` — hyw群 (data source, listen-only)
- `app.service-group-id` — 小群 (responds to queries)
- `app.target-bot-qq` — the reporting bot's QQ in hyw群
- `app.bot-qq` — self QQ (skipped to prevent self-reply loops)

Database schema is auto-initialized from `schema.sql` on startup (`spring.sql.init.mode: always`).

## simbot Bot Config

`simbot-bots/mybot.bot.json` defines the OneBot v11 connection. `botUniqueId` must match the QQ account running in NapCat. WS retry is set to effectively infinite (`2147483647` retries, 3.5s delay).

## Model Layer Convention

Lombok `@Data` + `@Builder` + `@NoArgsConstructor` + `@AllArgsConstructor` on all model/DTO classes. Static `empty()` factory methods on `DailyStatistics` and `GameStartInfo` for zero-value instances. `ParsedGameResult` contains an inner `PlayerResult` class.
