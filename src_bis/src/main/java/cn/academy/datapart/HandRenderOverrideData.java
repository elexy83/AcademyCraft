package cn.academy.datapart;

import cn.academy.client.render.util.IHandRenderer;
import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.util.Debug;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Port of HandRenderOverrideData (client only): the renderer that replaces the first person hand, if any.
 */
@RegDataPart(value = PlayerEntity.class, side = Side.CLIENT)
public class HandRenderOverrideData extends DataPart<PlayerEntity> {

    public static HandRenderOverrideData get(PlayerEntity p) {
        return EntityData.get(p).getPart(HandRenderOverrideData.class);
    }

    private IHandRenderer current = null;

    public void addInterrupt(IHandRenderer r) {
        current = r;
    }

    public void stopInterrupt(IHandRenderer r) {
        if (r == current)
            current = null;
    }

    public IHandRenderer getRenderer() {
        return Debug.assertNotNull(current);
    }

    public boolean isRendererPresent() {
        return current != null;
    }

}
