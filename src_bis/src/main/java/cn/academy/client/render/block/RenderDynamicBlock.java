package cn.academy.client.render.block;

import cn.lambdalib2.render.mc.LegacyTileRender;
import net.minecraft.block.entity.BlockEntity;

/**
 * Vanilla mc block rendering pipeline caches block rendering. If you want to render some block
 * that renders dynamically and wants to use the original IIcon approach, use this on your BlockEntity.
 * @author WeAthFolD
 * <p>
 * The original body was commented out ("TODO figure out how to render blocks properly"): this renderer draws nothing,
 * so the port doesn't register it.
 */
public class RenderDynamicBlock<T extends BlockEntity> extends LegacyTileRender<T> {

    @Override
    public void render(T te, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
    }

}
