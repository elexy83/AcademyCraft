package cn.academy.event.ability;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.entity.player.PlayerEntity;

/** Fired when a player's ability category changes (including removal). */
public class CategoryChangeEvent {

    public static final Event<Callback> EVENT = EventFactory.createArrayBacked(Callback.class,
            callbacks -> event -> { for (Callback c : callbacks) c.onCategoryChange(event); });

    public final PlayerEntity player;

    public CategoryChangeEvent(PlayerEntity player) { this.player = player; }

    public void dispatch() {
        EVENT.invoker().onCategoryChange(this);
    }

    @FunctionalInterface
    public interface Callback {
        void onCategoryChange(CategoryChangeEvent event);
    }
}
