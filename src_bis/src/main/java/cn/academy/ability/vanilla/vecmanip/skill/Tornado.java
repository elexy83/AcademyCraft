package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.vecmanip.client.effect.TornadoEffect;
import cn.academy.entity.ACEntities;
import cn.academy.entity.LocalEntity;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import static cn.lambdalib2.render.legacy.GL11.*;
import static cn.lambdalib2.util.VecUtils.copy;

/**
 * private class Tornado of PlasmaCannon.scala (client only): the tornado under the charging plasma.
 */
public class Tornado extends LocalEntity implements IRenderPass {

    public final PlasmaCannonContext ctx;

    public final TornadoEffect theTornado = new TornadoEffect(12, 8, 1, 0.3);

    public final PlayerEntity player;

    boolean dead = false;
    int deadTick = 0;

    /** Factory of the entity type (never spawned this way). */
    public Tornado(EntityType<? extends Tornado> type, World world) {
        super(type, world);
        ctx = null;
        player = null;
    }

    public Tornado(PlasmaCannonContext ctx) {
        super(ACEntities.PLASMA_TORNADO, ctx.player.getWorld());
        this.ctx = ctx;
        player = ctx.player;

        {
            Vec3d initPos;
            Vec3d p0 = copy(ctx.chargePosition);
            Vec3d p1 = new Vec3d(p0.x, p0.y - 20.0, p0.z);
            RayTraceResult result = Raytrace.perform(player.getWorld(), p0, p1, EntitySelectors.nothing());
            if (result.typeOfHit != RayTraceResult.Type.MISS) {
                initPos = result.hitVec;
            } else {
                initPos = p1;
            }
            this.setPosition(initPos.x, initPos.y, initPos.z);
        }

        ignoreCameraFrustum = true;
    }

    @Override
    public void tick() {
        if (ctx == null) {
            discard();
            return;
        }

        if (ctx.state == PlasmaCannonContext.STATE_GO || ctx.getStatus() == Context.Status.TERMINATED) {
            dead = true;
        }

        if (dead) {
            deadTick += 1;
            if (deadTick == 30) {
                discard();
            }
        }

        theTornado.alpha = alpha() * 0.5f;
    }

    float alpha() {
        if (!dead) {
            return age < 20.0f ? age / 20.0f : 1.0f;
        } else {
            return 1 - deadTick / 20.0f;
        }
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    /** @RegEntityRender(classOf[Tornado]) private class TornadoEntityRenderer */
    public static class TornadoEntityRenderer extends LegacyEntityRender<Tornado> {

        public TornadoEntityRenderer(EntityRendererFactory.Context m) {
            super(m);
        }

        @Override
        public void doRender(Tornado eff, double x, double y, double z, float v3, float v4) {
            glPushMatrix();
            glTranslated(x, y, z);

            glDisable(GL_ALPHA_TEST);
            TornadoEffect.TornadoRenderer.doRender(eff.theTornado);

            glPopMatrix();
        }

    }

}
