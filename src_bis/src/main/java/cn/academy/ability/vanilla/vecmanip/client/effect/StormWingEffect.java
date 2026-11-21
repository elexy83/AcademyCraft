package cn.academy.ability.vanilla.vecmanip.client.effect;

import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.vecmanip.skill.StormWingContext;
import cn.academy.entity.ACEntities;
import cn.academy.entity.LocalEntity;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.vis.CompTransform;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

import static cn.lambdalib2.render.legacy.GL11.*;

/**
 * class StormWingEffect of StormWingEffect.scala (client only): the four tornadoes on the player's back.
 */
public class StormWingEffect extends LocalEntity implements IRenderPass {

    public record SubEffect(TornadoEffect eff, CompTransform trans) {}

    public final StormWingContext ctx;

    public final List<SubEffect> tornadoList = new ArrayList<>();

    private final int sep = 45;

    public final AbstractClientPlayerEntity player;

    private final int TERMINATE_TICK = 15;

    private boolean terminated = false;
    private int terminateTick = 0;

    /** Factory of the entity type (never spawned this way). */
    public StormWingEffect(EntityType<? extends StormWingEffect> type, World world) {
        super(type, world);
        ctx = null;
        player = null;
    }

    public StormWingEffect(StormWingContext ctx) {
        super(ACEntities.STORM_WING_EFFECT, ctx.player.getWorld());
        this.ctx = ctx;

        for (int i = 0; i < 4; ++i) {
            tornadoList.add(new SubEffect(new TornadoEffect(2, 0.16, 1.0, 2.0), new CompTransform()));
        }

        tornadoList.get(0).trans().setTransform(-0.1, -0.3, 0.1).setRotation(0, sep, sep);
        tornadoList.get(1).trans().setTransform(0.1, -0.3, 0.1).setRotation(0, -sep, -sep);
        tornadoList.get(2).trans().setTransform(-0.1, -0.5, -0.1).setRotation(0, -sep, sep);
        tornadoList.get(3).trans().setTransform(0.1, -0.5, -0.1).setRotation(0, sep, -sep);

        player = (AbstractClientPlayerEntity) ctx.player;

        setRotation(player.bodyYaw, player.getPitch());
        updatePosition();
        ignoreCameraFrustum = true;
    }

    @Override
    public void tick() {
        if (ctx == null) {
            discard();
            return;
        }

        if (ctx.getStatus() == Context.Status.TERMINATED) {
            terminated = true;
        }

        if (terminated) {
            terminateTick += 1;

            if (terminateTick > TERMINATE_TICK) {
                discard();
            }
        }

        updatePosition();
        setRotation(player.bodyYaw, player.getPitch());

        double alpha;
        if (ctx.getState() == StormWingContext.STATE_CHARGE) {
            alpha = (double) ctx.getStateTick() / ctx.chargeTime * 0.7;
        } else if (!terminated) {
            alpha = 0.7;
        } else {
            alpha = 0.7 * (1 - (double) terminateTick / TERMINATE_TICK);
        }

        for (SubEffect sub : tornadoList) {
            sub.eff().alpha = alpha;
        }
    }

    private void updatePosition() {
        setPosition(player.getX(), player.getY() + 1.6, player.getZ());
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    /** @RegEntityRender(classOf[StormWingEffect]) class StormWingEffectRender */
    public static class StormWingEffectRender extends LegacyEntityRender<StormWingEffect> {

        public StormWingEffectRender(EntityRendererFactory.Context m) {
            super(m);
        }

        @Override
        public void doRender(StormWingEffect eff, double x, double y, double z, float pt, float v4) {
            glDisable(GL_ALPHA_TEST);
            glPushMatrix();

            glTranslated(x, y, z);

            glRotated(-eff.getYaw(), 0, 1, 0);
            glRotated(eff.getPitch() * 0.2, 1, 0, 0);
            glRotated(-70, 1, 0, 0);

            glTranslated(0, 0.2, -0.5);

            for (SubEffect sub : eff.tornadoList) {
                glPushMatrix();

                sub.trans().doTransform();
                TornadoEffect.TornadoRenderer.doRender(sub.eff());

                glPopMatrix();
            }

            glPopMatrix();
            glEnable(GL_ALPHA_TEST);
        }

    }

}
