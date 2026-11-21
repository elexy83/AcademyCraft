package cn.academy.event.ability;

import net.minecraft.entity.player.PlayerEntity;

/**
 * Fired both CLIENT and SERVER, when player has activated
 * his/her ability using activate key ('V').
 * @author WeAthFolD
 */
public class AbilityActivateEvent extends AbilityEvent {

    public AbilityActivateEvent(PlayerEntity _player) {
        super(_player);
    }

}