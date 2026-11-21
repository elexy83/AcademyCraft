package cn.academy.ability.vanilla.mentalout.vat;

import cn.academy.block.container.TechUIContainer;
import net.minecraft.entity.player.PlayerEntity;

/** The vat's screen has no slots: an information panel and the wireless page. */
public class ContainerExteriorVat extends TechUIContainer<TileExteriorVat> {

    public ContainerExteriorVat(PlayerEntity player, TileExteriorVat tile) {
        super(player, tile);
    }

}
