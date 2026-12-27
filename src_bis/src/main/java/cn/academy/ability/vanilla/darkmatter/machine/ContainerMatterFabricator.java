package cn.academy.ability.vanilla.darkmatter.machine;

import cn.academy.block.container.TechUIContainer;
import net.minecraft.entity.player.PlayerEntity;

/** The container of the matter fabricator's screen (no slots). */
public class ContainerMatterFabricator extends TechUIContainer<TileMatterFabricator> {

    public ContainerMatterFabricator(PlayerEntity player, TileMatterFabricator tile) {
        super(player, tile);
    }

}
