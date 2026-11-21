package cn.lambdalib2.particle;

import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;

/**
 * A delegator renderer for Sprite and Entities that implements ISpriteEntity.
 *
 * @author WeAthFolD
 */
public class RenderParticle<T extends Particle> extends LegacyEntityRender<T> {

    static Sprite sprite = new Sprite();

    public RenderParticle(EntityRendererFactory.Context m) {
        super(m);
        this.shadowOpacity = 0;
    }

    @Override
    public void doRender(T ent, double x, double y, double z, float a, float b) {
        if (RenderUtils.isInShadowPass())
            return;

        Particle ish = (Particle) ent;
        if (!ish.updated)
            return;

        ish.updateSprite(sprite);

        GL11.glAlphaFunc(GL11.GL_GREATER, 0.05f);
        GL11.glPushMatrix();

        if (ish.needViewOptimize()) {
            GL11.glTranslated(0, -0.2, 0);
        }

        GL11.glTranslated(x, y, z);
        if (ish.customRotation) {
            GL11.glRotatef(ish.getYaw(), 0, 1, 0);
            GL11.glRotatef(ish.getPitch(), 0, 0, 1);
        } else {
            GL11.glRotatef(180F - renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
            GL11.glRotatef(-renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
        }

        sprite.draw();

        GL11.glPopMatrix();
        GL11.glAlphaFunc(GL11.GL_GEQUAL, 0.1f);
    }

    @Override
    protected Identifier getEntityTexture(T p_110775_1_) {
        return null;
    }

}
