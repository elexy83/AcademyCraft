package cn.lambdalib2.renderhook;

import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.ViewOptimize;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;

import static cn.lambdalib2.render.legacy.GL11.*;

/**
 * @author WeAthFolD
 */
public class RenderDummy extends LegacyEntityRender<EntityDummy> {

    public RenderDummy(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityDummy entity, double x, double y, double z, float a, float b) {
        if (entity.data == null) return;

        glPushMatrix();
        glTranslated(x, y, z);

        boolean fp = ViewOptimize.isFirstPerson(entity);

        float yy, ly;
        if(fp) {
            yy = entity.rotationYawHead;
            ly = entity.lastRotationYawHead;
        } else {
            yy = entity.getYaw();
            ly = entity.lastRotationYaw;
        }

        float yaw = MathUtils.lerpf(ly, yy, b);
        glRotated(180 - yaw, 0, 1, 0);

        // Render hand

        if(fp) {
            glRotated(-entity.getPitch(), 1, 0, 0);
        } else {
            ViewOptimize.fixThirdPerson();
        }

        for(PlayerRenderHook hook : entity.data.renderers) {
            hook.renderHand(fp);
        }
        glPopMatrix();
    }

    @Override
    protected Identifier getEntityTexture(EntityDummy e) {
        return null;
    }

}
