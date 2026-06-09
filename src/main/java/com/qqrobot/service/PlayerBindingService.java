package com.qqrobot.service;

import com.qqrobot.model.BindingResult;
import com.qqrobot.model.PlayerBindingDO;

import java.util.List;
import java.util.Map;

public interface PlayerBindingService {

    /** 为当前QQ绑定一个对局播报玩家名 */
    BindingResult bindPlayerName(String playerQq, String playerName);

    /** 解绑当前QQ下的单个玩家名 */
    BindingResult unbindPlayerName(String playerQq, String playerName);

    /** 解绑当前QQ下的全部玩家名 */
    BindingResult unbindAll(String playerQq);

    /** 查询当前QQ绑定的全部玩家名 */
    List<String> getBoundPlayerNames(String playerQq);

    /** 通过玩家名反查绑定QQ，未绑定时返回null */
    String findQqByPlayerName(String playerName);

    /** 查询全部绑定，用于排行榜合并别名 */
    List<PlayerBindingDO> getAllBindings();

    /** 查询玩家名到QQ的映射，用于采集落库时补齐playerQq */
    Map<String, String> getNameToQqMap();
}
