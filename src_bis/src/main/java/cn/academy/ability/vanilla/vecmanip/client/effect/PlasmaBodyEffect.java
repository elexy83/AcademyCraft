package cn.academy.ability.vanilla.vecmanip.client.effect;

import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.vecmanip.skill.PlasmaCannonContext;
import cn.academy.client.CameraPosition;
import cn.academy.entity.ACEntities;
import cn.academy.entity.LocalEntity;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.GLSLMesh;
import cn.lambdalib2.render.legacy.LegacyMeshUtils;
import cn.lambdalib2.render.legacy.LegacyShaderProgram;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.EntityLook;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.MathUtils;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

import static cn.lambdalib2.render.legacy.GL11.*;
import static cn.lambdalib2.render.legacy.GL20.*;
import static cn.lambdalib2.util.RandUtils.rangef;
import static cn.lambdalib2.util.RandUtils.rangei;

/**
 * class PlasmaBodyEffect of PlasmaBodyEffect.scala (client only): the ray marched plasma of Plasma Cannon.
 * <p>
 * The modelview matrix that the original read back (glGetFloat(GL_MODELVIEW_MATRIX): the camera transform at the
 * render origin) is RenderSystem's modelview (camera rotation) times the emulated stack.
 * Kept from the original: updateAlpha restarts the timer every frame, so the balls' phases only use the frame time
 * (they barely move).
 */
public class PlasmaBodyEffect extends LocalEntity implements IRenderPass {

    public record TrigPar(float amp, float speed, float dphase) {
        float phase(float time) {
            return speed * time - dphase;
        }
    }

    public record BallInst(float size, Vector3f center, TrigPar hmove, TrigPar vmove) {}

    public final PlasmaCannonContext ctx;

    public final List<BallInst> balls = new ArrayList<>();

    public double initTime = GameTimer.getTime();
    public float alpha = 0.0f;

    /** Factory of the entity type (setSize(10, 10); never spawned this way). */
    public PlasmaBodyEffect(EntityType<? extends PlasmaBodyEffect> type, World world) {
        super(type, world);
        ctx = null;
    }

    public PlasmaBodyEffect(World world, PlasmaCannonContext ctx) {
        super(ACEntities.PLASMA_BODY_EFFECT, world);
        this.ctx = ctx;

        for (int i = 0; i < 4; ++i) {
            balls.add(new BallInst(rangef(1, 1.5f),
                new Vector3f(rangef(-1.5f, 1.5f), rangef(-1.5f, 1.5f), rangef(-1.5f, 1.5f)),
                nextTrigPar(),
                nextTrigPar()));
        }
        for (int i = 0, n = rangei(4, 6); i < n; ++i) {
            balls.add(new BallInst(rangef(0.1f, 0.3f),
                new Vector3f(rangef(-3f, 3f), rangef(-3f, 3f), rangef(-3f, 3f)),
                nextTrigPar(2.5f),
                nextTrigPar(2.5f)));
        }

        ignoreCameraFrustum = true;
    }

    private static TrigPar nextTrigPar() {
        return nextTrigPar(1.0f);
    }

    private static TrigPar nextTrigPar(float size) {
        float amp = rangef(1.4f, 2f) * size;
        float speed = rangef(0.5f, 0.7f);
        float dphase = rangef(0, MathUtils.PI_F * 2);

        return new TrigPar(amp, speed, dphase);
    }

    public double deltaTime() {
        return GameTimer.getTime() - initTime;
    }

    @Override
    public void tick() {
        if (ctx == null) {
            discard();
            return;
        }
        boolean terminated = ctx.getStatus() == Context.Status.TERMINATED;
        if (terminated && Math.abs(alpha) <= 1e-3f) {
            discard();
        }
    }

    public void updateAlpha() {
        double dt = deltaTime();
        boolean terminated = ctx.getStatus() == Context.Status.TERMINATED;
        float desiredAlpha = terminated ? 0 : 1;

        alpha = moveTowards(alpha, desiredAlpha, (float) dt * (terminated ? 1f : 0.3f));

        initTime = GameTimer.getTime();
    }

    private static float moveTowards(float from, float to, float max) {
        float delta = to - from;
        return from + Math.min(Math.abs(delta), max) * Math.signum(delta);
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    /** @RegEntityRender(classOf[PlasmaBodyEffect]) class PlasmaBodyRenderer */
    public static class PlasmaBodyRenderer extends LegacyEntityRender<PlasmaBodyEffect> {

        final GLSLMesh mesh = LegacyMeshUtils.createBillboard(new GLSLMesh(), -.5, -.5, .5, .5);

        final LegacyShaderProgram shader = new LegacyShaderProgram();

        final int pos_ballCount, pos_balls, pos_alpha;

        public PlasmaBodyRenderer(EntityRendererFactory.Context m) {
            super(m);
            shader.linkShader(Identifier.of("academy:shaders/plasma_body.vert"), GL_VERTEX_SHADER);
            shader.linkShader(Identifier.of("academy:shaders/plasma_body.frag"), GL_FRAGMENT_SHADER);
            shader.compile();

            pos_ballCount = shader.getUniformLocation("ballCount");
            pos_balls = shader.getUniformLocation("balls");
            pos_alpha = shader.getUniformLocation("alpha");
        }

        @Override
        public void doRender(PlasmaBodyEffect eff, double x, double y, double z, float partialTicks, float wtf) {
            if (eff.ctx == null) {
                return;
            }
            int size = 22;

            Vector3f playerPos = new Vector3f(
                (float) renderManager.viewerPosX,
                (float) renderManager.viewerPosY,
                (float) renderManager.viewerPosZ);

            Matrix4f matrix = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(GL11.getModelView());

            glDepthMask(false);
            glEnable(GL_BLEND);
            glDisable(GL_ALPHA_TEST);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            glUseProgram(shader.getProgramID());

            // update ball location
            float deltaTime = (float) eff.deltaTime();

            eff.updateAlpha();

            float alpha = (float) Math.pow(eff.alpha, 2);

            glUniform1i(pos_ballCount, eff.balls.size());
            for (int idx = 0; idx < eff.balls.size(); ++idx) {
                BallInst ball = eff.balls.get(idx);
                float hrphase = ball.hmove().phase(deltaTime);
                float vtphase = ball.vmove().phase(deltaTime);

                float dx = ball.hmove().amp() * MathHelper.sin(hrphase);
                float dy = ball.vmove().amp() * MathHelper.sin(vtphase);
                float dz = ball.hmove().amp() * MathHelper.cos(hrphase);

                Vector4f pos = new Vector4f(
                    (float) eff.getX() + ball.center().x + dx - playerPos.x,
                    (float) eff.getY() + ball.center().y + dy - playerPos.y,
                    (float) eff.getZ() + ball.center().z + dz - playerPos.z, 1);

                Vector4f camPos = matrix.transform(pos);
                glUniform4f(pos_balls + idx, camPos.x, camPos.y, -camPos.z, ball.size());
            }

            glUniform1f(pos_alpha, alpha);
            //

            Vec3d campos = CameraPosition.getVec3d();

            Vec3d delta = new Vec3d(x, y, z).subtract(campos);
            EntityLook yp = new EntityLook(delta);

            glPushMatrix();

            glTranslated(x, y, z);
            glRotated(-yp.yaw + 180, 0, 1, 0);
            glRotated(-yp.pitch, 1, 0, 0);
            glScaled(size, size, 1);

            mesh.draw(shader.getProgramID());

            glPopMatrix();

            glUseProgram(0);
            glEnable(GL_ALPHA_TEST);
            glDepthMask(true);
        }

    }

}
