package cn.academy.analytic.events;

import cn.academy.ability.Skill;
import net.minecraft.entity.player.PlayerEntity;
import cn.lambdalib2.event.Event;

public class AnalyticSkillEvent extends Event {
    private String skillName;
    private PlayerEntity player;

    public AnalyticSkillEvent(PlayerEntity p, Skill s){
        skillName = s.getName();
        player = p;
    }


    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public PlayerEntity getPlayer() {
        return player;
    }

    public void setPlayer(PlayerEntity player) {
        this.player = player;
    }
}
