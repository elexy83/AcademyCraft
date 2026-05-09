package cn.academy.event.ability;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.entity.player.PlayerEntity;

public class LevelChangeEvent {
    public static final Event<Callback> EVENT = EventFactory.createArrayBacked(Callback.class,
            callbacks -> event -> { for (Callback c : callbacks) c.onLevelChange(event); });

    public final PlayerEntity player;

    public LevelChangeEvent(PlayerEntity player) { this.player = player; }

    public void dispatch() { EVENT.invoker().onLevelChange(this); }

    @FunctionalInterface
    public interface Callback { void onLevelChange(LevelChangeEvent event); }
}
