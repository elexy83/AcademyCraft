package cn.academy.event;

import cn.academy.item.ItemMatterUnit.MatterMaterial;
import cn.lambdalib2.event.Event;
import net.minecraft.entity.player.PlayerEntity;

/**
 * @author WeAthFolD
 */
public class MatterUnitHarvestEvent extends Event {
    
    public final PlayerEntity player;
    public final MatterMaterial mat;
    
    public MatterUnitHarvestEvent(PlayerEntity _player, MatterMaterial _mat) {
        player = _player;
        mat = _mat;
    }
    
}