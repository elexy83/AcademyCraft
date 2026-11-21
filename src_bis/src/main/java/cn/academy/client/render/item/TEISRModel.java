package cn.academy.client.render.item;

import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.obj.ObjLegacyRender;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/**
 * A TileEntityItemStackRenderer drawing an OBJ model (client only).
 */
public class TEISRModel implements BakedModelForTEISR.TEISR {

    private final ObjLegacyRender _render;
    private final Matrix4f _mat;
    private final Identifier _tex;

    public TEISRModel(ObjLegacyRender model, Identifier texture, Matrix4f mat) {
        _render = model;
        _tex = texture;
        _mat = new Matrix4f(mat);
    }

    @Override
    public void renderByItem(ItemStack itemStackIn) {
        GL11.glPushMatrix();
        GL11.glMultMatrix(_mat);
        RenderUtils.loadTexture(_tex);
        _render.renderAll();
        GL11.glPopMatrix();
    }

}
