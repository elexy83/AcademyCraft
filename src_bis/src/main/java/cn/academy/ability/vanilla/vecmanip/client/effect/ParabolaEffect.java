package cn.academy.ability.vanilla.vecmanip.client.effect;

import cn.academy.Resources;
import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.vecmanip.skill.VecAccelContext;
import cn.academy.entity.ACEntities;
import cn.academy.entity.LocalEntity;
import cn.lambdalib2.render.legacy.ShaderSimple;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

import static cn.lambdalib2.render.legacy.GL11.*;
import static cn.lambdalib2.render.legacy.GL20.glUseProgram;

/**
 * class ParabolaEffect of ParabolaEffect.scala (client only): the trajectory preview of VecAccel.
 */
public class ParabolaEffect extends LocalEntity implements IRenderPass {

    public final VecAccelContext ctx;

    boolean canPerform = false;

    /** Factory of the entity type (never spawned this way). */
    public ParabolaEffect(EntityType<? extends ParabolaEffect> type, World world) {
        super(type, world);
        ctx = null;
    }

    public ParabolaEffect(VecAccelContext ctx) {
        super(ACEntities.PARABOLA_EFFECT, ctx.player.getWorld());
        this.ctx = ctx;

        this.setPosition(ctx.player.getX(), ctx.player.getY(), ctx.player.getZ());

        ignoreCameraFrustum = true;
    }

    @Override
    public void tick() {
        if (ctx == null) {
            discard();
            return;
        }
        this.setPosition(ctx.player.getX(), ctx.player.getY(), ctx.player.getZ());
        canPerform = ctx.canPerform;
        if (ctx.getStatus() == Context.Status.TERMINATED) {
            discard();
        }
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    /** @RegEntityRender(classOf[ParabolaEffect]) class ParabolaRenderer */
    public static class ParabolaRenderer extends LegacyEntityRender<ParabolaEffect> {

        final Identifier texture = Resources.getTexture("effects/glow_line");

        final List<Vec3d> vertices = new ArrayList<>();

        public ParabolaRenderer(EntityRendererFactory.Context m) {
            super(m);
        }

        @Override
        public void doRender(ParabolaEffect eff, double x, double y, double z, float partialTicks, float wtf) {
            if (MinecraftClient.getInstance().options.getPerspective().isFirstPerson() && eff.ctx != null) {
                VecAccelContext ctx = eff.ctx;
                Vec3d speed = ctx.initSpeed(partialTicks);
                PlayerEntity player = ctx.player;

                float yawLerp = MathUtils.lerpf(player.prevYaw, player.getYaw(), partialTicks),
                    pitchLerp = MathUtils.lerpf(player.prevPitch, player.getPitch(), partialTicks);

                Vec3d lookFix = VecUtils.toDirVector(yawLerp, pitchLerp);
                Vec3d lookRot = new Vec3d(lookFix.x, 0, lookFix.z);
                lookRot = lookRot.rotateY(90); // 90 radians, as in the original (rotateYaw)
                lookRot = VecUtils.multiply(lookRot.normalize(), -0.08);
                lookRot = new Vec3d(lookRot.x, 1.56, lookRot.z);

                Vec3d pos = VecUtils.subtract(lookRot, VecUtils.multiply(lookFix, 0.12));

                vertices.clear();

                double dt = 0.02;

                for (int i = 0; i < 100; ++i) {
                    vertices.add(pos);
                    speed = VecUtils.multiply(speed, 0.98);
                    pos = pos.add(VecUtils.multiply(speed, dt));
                    speed = new Vec3d(speed.x, speed.y - dt * 1.9, speed.z);
                }

                glEnable(GL_BLEND);
                glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
                RenderUtils.loadTexture(texture);
                ShaderSimple.instance().useProgram();
                glDisable(GL_CULL_FACE);
                glDisable(GL_ALPHA_TEST);
                glColor4f(1, 1, 1, 0.6f);
                for (int idx = 1; idx < vertices.size(); ++idx) {
                    double h = .02;

                    Vec3d prev = vertices.get(idx - 1), cur = vertices.get(idx);

                    float alpha = 0.7f * (1 - idx * 0.03f);
                    if (eff.canPerform) {
                        glColor4f(1, 1, 1, alpha);
                    } else {
                        glColor4f(1, 0.2f, 0.2f, alpha);
                    }

                    glBegin(GL_QUADS);
                    glTexCoord2d(0, 0);
                    glVertex3d(prev.x, prev.y + h, prev.z);

                    glTexCoord2d(0, 1);
                    glVertex3d(prev.x, prev.y - h, prev.z);

                    glTexCoord2d(1, 1);
                    glVertex3d(cur.x, cur.y - h, cur.z);

                    glTexCoord2d(1, 0);
                    glVertex3d(cur.x, cur.y + h, cur.z);
                    glEnd();
                }
                glEnable(GL_ALPHA_TEST);
                glEnable(GL_CULL_FACE);
                glUseProgram(0);
            }
        }

    }

}
