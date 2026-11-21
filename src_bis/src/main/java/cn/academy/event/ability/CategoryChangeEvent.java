package cn.academy.event.ability;

import net.minecraft.entity.player.PlayerEntity;

/**
 * Fired in both sides, when the player category has just changed.
 * @author WeAthFolD
 */
public class CategoryChangeEvent extends AbilityEvent {

    public CategoryChangeEvent(PlayerEntity _player) {
        super(_player);
    }
    
}