package com.qqrobot.service;

import com.qqrobot.model.ParsedGameResult;

public interface GameRecordService {

    /** 将对局结果批量落库 */
    int saveGameResult(ParsedGameResult result);

    /** 保存单条记录 */
    int saveSingleRecord(ParsedGameResult.PlayerResult player, ParsedGameResult context);
}
