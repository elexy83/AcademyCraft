package cn.academy.event.ability;

import net.minecraft.entity.player.PlayerEntity;

/**
 * Fired when player is overloaded.
 * Side: Server only
 */
public class OverloadEvent extends AbilityEvent {
    public OverloadEvent(PlayerEntity _player) {
        super(_player);
    }
}