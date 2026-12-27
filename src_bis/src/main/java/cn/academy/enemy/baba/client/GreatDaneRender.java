package cn.academy.enemy.baba.client;

import cn.academy.Resources;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.enemy.baba.EntityGreatDane;
import cn.academy.enemy.client.BoneModel;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a Type: Great Dane (client only) with its model and its baked texture (models/entity/great_dane.bin,
 * textures/entities/great_dane.png: tools/baba/dog_blender.py on the skeleton of tools/baba/great_dane.py),
 * posed every frame: a trot blending into a gallop, the head following its target, the trunk telescoping out of the
 * muzzle to lash like a whip (overhead: drawn back, then a wave snapping it forward from its base to its tip; or
 * diagonally: drawn down to its left, then lashed up to its right), the lunge of a ram, the roll of its leaps aside, legs tucked in the air; it falls on its side when
 * destroyed.
 */
public class GreatDaneRender extends LegacyEntityRender<EntityGreatDane> {

    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");
    static final Identifier TEXTURE = Resources.getTexture("entities/great_dane");
    private static final RenderLayer BODY = RenderLayer.of("academy_great_dane", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 18, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    /** SILVER, SEAM, JOINT, VISOR, TRUNK, PAD (see dog_blender.py): all in the texture. */
    private static final float[][] WHITE = new float[8][];

    static {
        java.util.Arrays.fill(WHITE, new float[] { 1, 1, 1 });
    }

    private static final float SEG_LEN = 0.13f, SEG_STEP = 0.12f;
    private static final double DETAIL_DIST_SQ = 20 * 20;

    private Rig rig;

    public GreatDaneRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        shadowRadius = 0.5f;
        SmoothTexture.register(TEXTURE);   // (made again each time the resources are loaded)
    }

    @Override
    public void doRender(EntityGreatDane e, double x, double y, double z, float yaw, float pt) {
        BoneModel model = BoneModel.get("great_dane");
        if (model == null) {
            return;
        }
        if (rig == null || rig.model != model) {
            rig = new Rig(model);
        }
        float bodyYaw = MathHelper.lerpAngleDegrees(pt, e.prevBodyYaw, e.bodyYaw);
        float headYaw = MathHelper.lerpAngleDegrees(pt, e.prevHeadYaw, e.headYaw);
        Matrix4f[] w = pose(rig, e, pt, MathHelper.clamp(MathHelper.wrapDegrees(headYaw - bodyYaw), -45, 45));
        MatrixStack ms = GL11.getMatrices();
        ms.push();
        ms.translate(x, y, z);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
        model.draw(ms, w, currentVertexConsumers.getBuffer(BODY), WHITE, m -> true,
                true, x * x + y * y + z * z < DETAIL_DIST_SQ, currentLight, LivingEntityRenderer.getOverlay(e, 0));
        ms.pop();
    }

    private static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static Matrix4f[] pose(Rig r, EntityGreatDane e, float pt, float headRel) {
        BonePose p = new BonePose(r.model);
        float phi = e.limbAnimator.getPos(pt) * 0.75f;
        float sp = Math.min(1, e.limbAnimator.getSpeed(pt) * 2);
        float run = MathHelper.lerp(pt, e.prevRunAnim, e.runAnim);
        float ext = MathHelper.lerp(pt, e.prevTrunkAnim, e.trunkAnim);
        float air = MathHelper.lerp(pt, e.prevAirAnim, e.airAnim);
        float t = e.clientActionTicks + pt;
        byte act = e.clientAction;
        float jump = act == EntityGreatDane.ACT_DODGE_RIGHT ? air : act == EntityGreatDane.ACT_DODGE_LEFT ? -air : 0;
        float crouch = act == EntityGreatDane.ACT_RAM ? 0.6f * (1 - smooth(t / 10)) : 0;
        // the lash of the trunk: drawn back and up, then a wave runs from its base to its tip and snaps it forward
        boolean whip = EntityGreatDane.isLash(act);
        boolean diag = act == EntityGreatDane.ACT_TRUNK_DIAG;
        float turn = 0;
        int n = r.trunk.length;
        float[] jx = new float[n], jy = new float[n];
        float nod = 0;
        if (whip) {
            ext = EntityGreatDane.whipExtension(t);
            int side = ((e.age - e.clientActionTicks) / 7 + e.getId()) % 2 == 0 ? 1 : -1;
            float settle = smooth((t - 9) / 4f);
            for (int k = 0; k < n; ++k) {
                float wind = smooth(t / 4f);
                float snap = smooth((t - 4 - 0.32f * k) / 1.4f);
                float over = snap * (1 - smooth((t - 5.5f - 0.32f * k) / 3f));
                if (diag) {
                    // diagonal: drawn down to its left (the bottom right seen from its target), lashed up to its right
                    jx[k] = (0.2f * wind * (1 - snap) - 0.07f * snap - 0.06f * over) * (1 - settle);
                    jy[k] = (0.22f * wind * (1 - snap) - 0.12f * snap - 0.1f * over) * (1 - settle);
                } else {
                    // overhead: drawn back and up, then snapped forward
                    jx[k] = (-0.3f * wind * (1 - snap) + 0.08f * snap + 0.1f * over) * (1 - settle);
                    jy[k] = side * 0.12f * MathHelper.sin(MathHelper.PI * snap) * (1 - settle);
                }
            }
            if (diag) {
                nod = (0.12f * smooth(t / 4f) - 0.3f * smooth((t - 4.5f) / 2f)) * (1 - settle);
                turn = (0.25f * smooth(t / 4f) - 0.55f * smooth((t - 4.5f) / 2f)) * (1 - settle);
            } else {
                nod = (-0.2f * smooth(t / 4f) + 0.38f * smooth((t - 4.5f) / 2f)) * (1 - settle);
            }
        } else {
            float curl = 0.02f * MathHelper.sin((e.age + pt) * 0.1f);
            for (int k = 0; k < n; ++k) {
                jx[k] = curl * ext;
            }
        }
        float aim = MathHelper.lerp(pt, e.prevPitch, e.getPitch()) * MathHelper.RADIANS_PER_DEGREE * 0.7f;
        float death = e.deathTime > 0 ? Math.min(1, (e.deathTime - 1 + pt) / 12f) : 0;
        crouch = Math.max(crouch, death);
        float tuck = Math.max(Math.abs(jump), air * 0.6f);

        float bob = 0.02f * MathHelper.cos(2 * phi) * sp - 0.12f * crouch + 0.06f * MathHelper.sin(phi) * run;
        float bodyPitch = 0.08f * MathHelper.sin(phi) * run;
        p.rot[r.root].rotateZ(0.35f * jump);
        p.off[r.root].set(0, bob, 0);
        p.rot[r.body].rotateX(bodyPitch);
        p.rot[r.hips].rotateX(-0.12f * MathHelper.sin(phi + 0.6f) * run);
        p.rot[r.neck].rotateX(0.25f * run + 0.15f * crouch - 0.1f * ext);
        p.rot[r.head].rotateY(-headRel * MathHelper.RADIANS_PER_DEGREE + turn)
                .rotateX(-0.25f * run - 0.15f * crouch + 0.1f * ext + aim + nod);
        for (int k = 0; k < n; ++k) {
            float back = k > 0 ? -SEG_STEP * (1 - ext) : -SEG_LEN * (1 - ext);
            p.rot[r.trunk[k]].rotateY(jy[k]).rotateX(jx[k]);
            p.off[r.trunk[k]].set(r.snout).mul(back);
        }
        for (int i = 0; i < 2; ++i) {
            int s = i == 0 ? -1 : 1;
            float phF = phi + (s < 0 ? 0 : MathHelper.PI), phH = phi + (s < 0 ? MathHelper.PI : 0);
            phF = phF * (1 - run) + (phi + 0.3f * s) * run;
            phH = phH * (1 - run) + (phi + MathHelper.PI + 0.3f * s) * run;
            float amp = 0.45f * sp + 0.35f * run;
            float fUp = -MathHelper.sin(phF) * amp, fKnee = Math.max(0, MathHelper.cos(phF)) * (0.7f * sp + 0.6f * run);
            float hUp = -MathHelper.sin(phH) * amp, hKnee = Math.max(0, MathHelper.cos(phH)) * (0.5f * sp + 0.5f * run);
            fUp += (-0.6f - fUp) * tuck;
            fKnee += (0.9f - fKnee) * tuck;
            hUp += (0.5f - hUp) * tuck;
            hKnee += (0.8f - hKnee) * tuck;
            fUp += 0.35f * crouch;
            fKnee += 0.5f * crouch;
            hUp += -0.5f * crouch;
            hKnee += 0.9f * crouch;
            float splay = 0.1f * s * Math.abs(jump) + 0.25f * s * death;
            p.rot[r.flUpper[i]].rotateZ(splay).rotateX(fUp - bodyPitch);
            p.rot[r.flLower[i]].rotateX(-fKnee);
            p.rot[r.flPaw[i]].rotateX(fKnee * 0.6f);
            p.rot[r.hlUpper[i]].rotateZ(splay).rotateX(hUp);
            p.rot[r.hlLower[i]].rotateX(hKnee);
            p.rot[r.hlMeta[i]].rotateX(-hKnee * 1.1f);
            p.rot[r.ear[i]].rotateX(-0.5f * run - 0.4f * death);
        }
        p.rot[r.tail].rotateX(0.4f * run - 0.2f * crouch);
        Matrix4f root = new Matrix4f();
        if (death > 0) { // it falls on its side
            float side = (e.getId() & 1) == 0 ? 1 : -1;
            root.translate(0.4f * side, 0, 0).rotateZ(side * MathHelper.HALF_PI * smooth(death)).translate(-0.4f * side, 0, 0);
        }
        return p.solve(root);
    }

    /** The bones of the model. */
    private static final class Rig {
        final BoneModel model;
        final int root, body, hips, neck, head, tail;
        final int[] trunk, ear = new int[2], flUpper = new int[2], flLower = new int[2], flPaw = new int[2],
                hlUpper = new int[2], hlLower = new int[2], hlMeta = new int[2];
        /** The axis of the muzzle (and of the folded trunk). */
        final Vector3f snout;

        Rig(BoneModel m) {
            model = m;
            root = m.bone("root");
            body = m.bone("body");
            hips = m.bone("hips");
            neck = m.bone("neck");
            head = m.bone("head");
            tail = m.bone("tail");
            int n = 0;
            while (has(m, "trunk" + (n + 1))) {
                ++n;
            }
            trunk = new int[n];
            for (int k = 0; k < n; ++k) {
                trunk[k] = m.bone("trunk" + (k + 1));
            }
            snout = n > 1 ? m.rel(trunk[1], trunk[0]).normalize() : new Vector3f(0, 0, 1);
            String[] sides = { "r", "l" };
            for (int i = 0; i < 2; ++i) {
                ear[i] = m.bone("ear_" + sides[i]);
                flUpper[i] = m.bone("fl_upper_" + sides[i]);
                flLower[i] = m.bone("fl_lower_" + sides[i]);
                flPaw[i] = m.bone("fl_paw_" + sides[i]);
                hlUpper[i] = m.bone("hl_upper_" + sides[i]);
                hlLower[i] = m.bone("hl_lower_" + sides[i]);
                hlMeta[i] = m.bone("hl_meta_" + sides[i]);
            }
        }

        private static boolean has(BoneModel m, String name) {
            for (String s : m.names) {
                if (s.equals(name)) {
                    return true;
                }
            }
            return false;
        }
    }

}
