package cn.academy.analytic.events;

import net.minecraft.entity.player.PlayerEntity;
import cn.lambdalib2.event.Event;

public class AnalyticLevelUpEvent extends Event {
    private PlayerEntity entityPlayer;
    public AnalyticLevelUpEvent(PlayerEntity entity){
        this.entityPlayer = entity;
    }

    public PlayerEntity getEntityPlayer() {
        return entityPlayer;
    }

    public void setEntityPlayer(PlayerEntity entityPlayer) {
        this.entityPlayer = entityPlayer;
    }
}
