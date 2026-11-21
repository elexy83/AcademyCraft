package cn.academy.event.ability;

import net.minecraft.entity.player.PlayerEntity;

/**
 * Fired at server when player's ability level has changed.
 * @author WeAthFolD
 */
public class LevelChangeEvent extends AbilityEvent {
    
    public LevelChangeEvent(PlayerEntity p) {
        super(p);
    }
    
}