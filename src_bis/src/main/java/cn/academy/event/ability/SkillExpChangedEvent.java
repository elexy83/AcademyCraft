package cn.academy.event.ability;

import cn.academy.ability.Skill;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.entity.player.PlayerEntity;

public class SkillExpChangedEvent {
    public static final Event<Callback> EVENT = EventFactory.createArrayBacked(Callback.class,
            callbacks -> event -> { for (Callback c : callbacks) c.onExpChanged(event); });

    public final PlayerEntity player;
    public final Skill skill;

    public SkillExpChangedEvent(PlayerEntity player, Skill skill) {
        this.player = player;
        this.skill = skill;
    }

    public void dispatch() { EVENT.invoker().onExpChanged(this); }

    @FunctionalInterface
    public interface Callback { void onExpChanged(SkillExpChangedEvent event); }
}
