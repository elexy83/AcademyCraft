package cn.academy.network;

import cn.academy.ability.Skill;

public interface IClientSender {
    void sendContextActivate(String typeId, Skill skill);
    void sendContextMessage(int serverID, String channel, Object[] args);
}
