package cn.academy.event.ability;

import net.minecraft.entity.player.PlayerEntity;


/**
 * Fired only in client, when the player has just changed his preset using the
 * Preset Switch key(default 'C').
 * @author WeAthFolD
 */
public class PresetSwitchEvent extends AbilityEvent {

    public PresetSwitchEvent(PlayerEntity _player) {
        super(_player);
    }

}