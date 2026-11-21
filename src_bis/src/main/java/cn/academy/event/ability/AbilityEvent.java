package cn.academy.event.ability;

import cn.academy.datapart.AbilityData;
import cn.lambdalib2.event.Event;
import net.minecraft.entity.player.PlayerEntity;

/**
 * @author WeAthFolD
 */
public abstract class AbilityEvent extends Event {
    
    public final PlayerEntity player;
    
    public AbilityEvent(PlayerEntity _player) {
        player = _player;
    }
    
    public AbilityData getAbilityData() {
        return AbilityData.get(player);
    }
    
}