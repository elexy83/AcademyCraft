package cn.academy.client.render.entity.ray;

import cn.academy.client.render.entity.RendererList;
import cn.academy.entity.IRay;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/**
 * @author WeAthFolD
 */
public class RendererRayComposite extends RendererList {

    public RendererRayGlow glow;
    public RendererRayCylinder cylinderIn, cylinderOut;

    public RendererRayComposite(EntityRendererFactory.Context manager, String name) {
        super(manager);
        append(glow = RendererRayGlow.createFromName(manager, name));
        append(cylinderIn = new RendererRayCylinder(manager, 0.05f));
        append(cylinderOut = new RendererRayCylinder(manager, 0.08f));
        cylinderIn.headFix = 0.98;
    }

    @Override
    public void doRender(Entity ent, double x, double y, double z, float a, float b) {
        ((IRay) ent).onRenderTick();
        super.doRender(ent, x, y, z, a, b);
    }

    public void plainDoRender(Entity ent, double x, double y, double z, float a, float b) {
        super.doRender(ent, x, y, z, a, b);
    }

    @Override
    protected Identifier getEntityTexture(Entity p_110775_1_) {
        return null;
    }

}
