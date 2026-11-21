package cn.academy.ability.vanilla.generic.client.effect;

import cn.academy.Resources;
import cn.academy.client.CameraPosition;
import cn.academy.entity.ACEntities;
import cn.academy.entity.LocalEntity;
import cn.lambdalib2.render.legacy.Tessellator;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.EntityLook;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import static cn.lambdalib2.render.legacy.GL11.*;
import static cn.lambdalib2.util.VecUtils.subtract;

/**
 * class SmokeEffect of SmokeEffect.scala (client only).
 * <p>
 * 1.12's forceSpawn (spawning outside loaded chunks) is kept as a field: client side effect entities are always added.
 *
 * @author WeAthFolD
 */
public class SmokeEffect extends LocalEntity implements IRenderPass {

    public boolean forceSpawn = false;

    final double initTime = time();

    public float rotation = 0.0f;
    public float size = 1.0f;

    private final float lifeModifier = 0.5f + random.nextFloat() * 0.2f;

    private final float rotSpeed = 0.3f * (random.nextFloat() + 3);

    final int frame = random.nextInt(4);

    /** Factory of the entity type (setSize(1, 1)). */
    public SmokeEffect(EntityType<? extends SmokeEffect> type, World world) {
        super(type, world);
    }

    public SmokeEffect(World world) {
        super(ACEntities.SMOKE_EFFECT, world);
    }

    @Override
    public void tick() {
        rotation += rotSpeed;

        Vec3d motion = getVelocity();
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);

        if (deltaTime() >= 4f) {
            discard();
        }
    }

    float alpha() {
        float dt = (float) (deltaTime() / lifeModifier);
        float ret;
        if (dt <= 0.3f) {
            ret = dt / 0.3f;
        } else if (dt <= 1.5f) {
            ret = 1.0f;
        } else if (dt <= 2) {
            ret = 1 - (dt - 1.5f) / 0.5f;
        } else {
            ret = 0.0f;
        }
        return 1.0f * ret;
    }

    private double deltaTime() {
        return time() - initTime;
    }

    private static double time() {
        return GameTimer.getTime();
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    /** @RegEntityRender(classOf[SmokeEffect]) class SmokeEffectRenderer */
    public static class SmokeEffectRenderer extends LegacyEntityRender<SmokeEffect> {

        final Identifier texture = Resources.preloadTexture("effects/smokes");

        public SmokeEffectRenderer(EntityRendererFactory.Context m) {
            super(m);
        }

        @Override
        public void doRender(SmokeEffect eff, double x, double y, double z, float pt, float wtf) {
            Vec3d campos = CameraPosition.getVec3d();
            Vec3d delta = subtract(new Vec3d(x, y, z), campos);
            EntityLook look = new EntityLook(delta);

            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            glDisable(GL_ALPHA_TEST);
            glDisable(GL_CULL_FACE);
            glPushMatrix();
            glTranslated(x, y, z);

            glRotated(-look.yaw + 180, 0, 1, 0);//TODO
            glRotated(-look.pitch, 1, 0, 0);
            glScaled(eff.size, eff.size, 1);

            double u = (eff.frame % 2) / 2.0, v = (eff.frame / 2) / 2.0;

            Tessellator t = Tessellator.instance;
            glColor4f(1, 1, 1, eff.alpha());
            RenderUtils.loadTexture(texture);

            t.startDrawingQuads();
            t.addVertexWithUV(-1, -1, 0, u, v);
            t.addVertexWithUV(-1, 1, 0, u, v + 0.5);
            t.addVertexWithUV(1, 1, 0, u + 0.5, v + 0.5);
            t.addVertexWithUV(1, -1, 0, u + 0.5, v);
            t.draw();

            glPopMatrix();
            glEnable(GL_CULL_FACE);
            glEnable(GL_ALPHA_TEST);
        }

    }

}
