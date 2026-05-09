package cn.academy.event.ability;

import cn.academy.ability.Skill;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.entity.player.PlayerEntity;

/** Fired when a player learns a skill. */
public class SkillLearnEvent {

    public static final Event<Callback> EVENT = EventFactory.createArrayBacked(Callback.class,
            callbacks -> event -> { for (Callback c : callbacks) c.onSkillLearn(event); });

    public final PlayerEntity player;
    public final Skill skill;

    public SkillLearnEvent(PlayerEntity player, Skill skill) {
        this.player = player;
        this.skill = skill;
    }

    public void dispatch() {
        EVENT.invoker().onSkillLearn(this);
    }

    @FunctionalInterface
    public interface Callback {
        void onSkillLearn(SkillLearnEvent event);
    }
}
