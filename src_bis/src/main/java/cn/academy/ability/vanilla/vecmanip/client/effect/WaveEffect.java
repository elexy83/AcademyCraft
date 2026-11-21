package cn.academy.ability.vanilla.vecmanip.client.effect;

import cn.academy.Resources;
import cn.academy.entity.ACEntities;
import cn.academy.entity.LocalEntity;
import cn.lambdalib2.render.legacy.LegacyMesh;
import cn.lambdalib2.render.legacy.LegacyMeshUtils;
import cn.lambdalib2.render.legacy.SimpleMaterial;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.vis.curve.CubicCurve;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

import static cn.lambdalib2.render.legacy.GL11.*;
import static cn.lambdalib2.util.MathUtils.clampd;

/**
 * class WaveEffect of WaveEffect.scala (client only): the rings shown where VecDeviation / VecReflection / Groundshock
 * affected something.
 */
public class WaveEffect extends LocalEntity implements IRenderPass {

    public static class Ring {
        final int life;
        double offset;
        final double size;
        final int timeOffset;

        Ring(int life, double offset, double size, int timeOffset) {
            this.life = life;
            this.offset = offset;
            this.size = size;
            this.timeOffset = timeOffset;
        }
    }

    public final int rings;
    public final double size;

    public final List<Ring> ringList = new ArrayList<>();
    public final int life = 15;

    /** Factory of the entity type (never spawned this way). */
    public WaveEffect(EntityType<? extends WaveEffect> type, World world) {
        super(type, world);
        rings = 0;
        size = 0;
    }

    public WaveEffect(World world, int rings, double size) {
        super(ACEntities.WAVE_EFFECT, world);
        this.rings = rings;
        this.size = size;

        for (int idx = 0; idx < rings; ++idx) {
            ringList.add(new Ring(
                RandUtils.rangei(8, 12),
                idx * 1.5 + RandUtils.ranged(-.3, .3),
                size * RandUtils.ranged(0.8, 1.2),
                idx * 2 + RandUtils.rangei(-1, 1)));
        }

        ignoreCameraFrustum = true;
    }

    /** onUpdate of 1.12 (without the base update) */
    @Override
    public void tick() {
        if (age >= life) {
            discard();
        }
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    /** @RegEntityRender(classOf[WaveEffect]) class WaveEffectRenderer */
    public static class WaveEffectRenderer extends LegacyEntityRender<WaveEffect> {

        final CubicCurve alphaCurve = new CubicCurve();

        final Identifier texture = Resources.getTexture("effects/glow_circle");

        final LegacyMesh mesh = new LegacyMesh();
        final SimpleMaterial material = new SimpleMaterial(texture).setIgnoreLight();

        final CubicCurve sizeCurve = new CubicCurve();

        public WaveEffectRenderer(EntityRendererFactory.Context m) {
            super(m);
            alphaCurve.addPoint(0, 0);
            alphaCurve.addPoint(0.2, 1);
            alphaCurve.addPoint(0.5, 1);
            alphaCurve.addPoint(0.8, 1);
            alphaCurve.addPoint(1, 0);

            LegacyMeshUtils.createBillboard(mesh, -.5, -.5, 1, 1);

            sizeCurve.addPoint(0, 0.4);
            sizeCurve.addPoint(0.2, 0.8);
            sizeCurve.addPoint(2.5, 1.5);
        }

        @Override
        public void doRender(WaveEffect effect, double x, double y, double z, float v3, float v4) {
            double maxAlpha = clampd(0, 1, alphaCurve.valueAt((double) effect.age / effect.life));

            glDisable(GL_CULL_FACE);
            glDisable(GL_DEPTH_TEST);
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            glPushMatrix();
            glTranslated(x, y, z);
            glRotated(-effect.getYaw(), 0, 1, 0);
            glRotated(effect.getPitch(), 1, 0, 0);

            double zOffset = effect.age / 40.0;

            glTranslated(0, 0, zOffset);

            for (Ring ring : effect.ringList) {
                float alpha = (float) clampd(0, 1, alphaCurve.valueAt((double) (effect.age - ring.timeOffset) / ring.life));
                float realAlpha = (float) Math.min(maxAlpha, alpha);

                if (realAlpha > 0) {
                    glPushMatrix();
                    glTranslated(0, 0, ring.offset);

                    double sizeScale = sizeCurve.valueAt(MathUtils.clampd(0, 1.62, effect.age / 20.0));
                    glScaled(ring.size * sizeScale, ring.size * sizeScale, 1);
                    material.color.setAlpha(Colors.f2i(realAlpha * 0.7f));
                    mesh.draw(material);
                    glPopMatrix();
                }
            }

            glPopMatrix();
            glEnable(GL_CULL_FACE);
            glEnable(GL_DEPTH_TEST);
        }

    }

}
