package cn.academy.client.render.entity;

import cn.academy.Resources;
import cn.academy.client.render.util.SimpleModelBiped;
import cn.academy.entity.EntityTPMarking;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.GL20;
import cn.lambdalib2.render.legacy.ShaderSimple;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;

/**
 * @author WeathFolD
 * <p>
 * @RegEntityRender(EntityTPMarking.class) (client only)
 */
public class MarkRender<T extends EntityTPMarking> extends LegacyEntityRender<T> {

    {
        shadowOpacity = 0;
    }

    protected Identifier[] tex = Resources.getEffectSeq("tp_mark", 7);
    protected SimpleModelBiped model = new SimpleModelBiped();

    public MarkRender(EntityRendererFactory.Context renderManager) {
        super(renderManager);
    }

    @Override
    public void doRender(T mark, double x, double y, double z, float var8, float var9) {
        if (RenderUtils.isInShadowPass())
            return;
        if (!mark.firstUpdated())
            return;

        int texID = (int) ((mark.age / 2.5) % tex.length);

        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glPushMatrix();
        {
            GL11.glTranslated(x, y, z);

            GL11.glRotated(-mark.getYaw(), 0, 1, 0);
            GL11.glScaled(-1, -1, 1);
            ShaderSimple.instance().useProgram();
            RenderUtils.loadTexture(tex[texID]);

            if (!mark.available) {
                GL11.glColor4d(1, 0.2, 0.2, 1);
            } else {
                GL11.glColor4d(1, 1, 1, 1);
            }

            model.draw();
            GL20.glUseProgram(0);
        }
        GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_CULL_FACE);
    }

}
