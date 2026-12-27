package cn.academy.cyborg.client;

import cn.academy.AcademyCraft;
import cn.academy.Resources;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.client.RemoteState;
import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgData.Act;
import cn.academy.cyborg.CyborgEffects;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.CyborgSlot;
import cn.academy.cyborg.EntityWaterSlash;
import cn.academy.cyborg.WaterSlash;
import cn.academy.enemy.client.BoneModel;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the cyborg parts of a player (client only, see CYBORG.md): the bones of models/entity/cyborg_parts.bin, with its texture
 * (both made by Blender: tools/cyborg/parts.py), on the parts of the player model that they follow, in third person
 * (CyborgPartsFeature) and on his arms in first person (CyborgHands); the extra arm (CyborgArmRender); the blade of nitrogen (its
 * wave: WaterSlashRender), the trail of the ultrasonic blade, the ice. Their lights only shine when they are used.
 * Space of a bone: blocks from the pivot of its part, +x his left, +y up, +z his front.
 */
public final class CyborgPartsRender {

    private CyborgPartsRender() {}

    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");
    private static final Identifier ICE_BLOCK = Identifier.ofVanilla("textures/block/ice.png"),
            REMOTE = AcademyCraft.id("textures/items/remote_control_3d.png");

    static final Identifier TEXTURE = Resources.getTexture("entities/cyborg_parts");
    private static final RenderLayer BODY = RenderLayer.of("academy_cyborg_parts", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 18, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));

    /** The materials of tools/cyborg/parts.py: baked (their colors are in the texture) before CYAN; lights; glass. */
    private static final int CYAN = 7, GREEN = 8, STAR = 9, COLD = 10, ICE = 11, EDGE = 12, GLASS = 13;
    private static final float[][] WHITE = new float[GLASS + 1][], LIGHTS = new float[GLASS + 1][], TINTED = new float[GLASS + 1][3];

    static {
        for (int i = 0; i <= GLASS; ++i) {
            WHITE[i] = new float[] { 1, 1, 1 };
            LIGHTS[i] = new float[] { 1, 1, 1 };
        }
        LIGHTS[CYAN] = new float[] { 0.45f, 0.88f, 1.0f };
        LIGHTS[GREEN] = new float[] { 0.72f, 1.0f, 0.74f };
        LIGHTS[STAR] = new float[] { 1.0f, 0.88f, 0.50f };
        LIGHTS[COLD] = new float[] { 0.80f, 0.94f, 1.0f };   // frosted: the nitrogen of the cutter, the coolant of the brain
        LIGHTS[ICE] = new float[] { 0.80f, 0.96f, 1.0f };
        LIGHTS[EDGE] = new float[] { 0.88f, 0.96f, 1.0f };
    }

    private static final float PX = 1 / 16f;
    /** Where the blade is hinged, where the nitrogen comes out: the mouth of the slit over the back of the wrist, the outer side of
     *  the arm (in the space of the left arm; tools/cyborg/parts.py: HINGE, NOZZLE). */
    private static final float HINGE_X = 3.6f * PX, HINGE_Y = -8.6f * PX, NOZZLE_X = 3.58f * PX, NOZZLE_Y = -8.32f * PX, NOZZLE_Z = 0;
    /** Half the length of that slit: the blade is that wide where it comes out. */
    private static final double SLIT = 1.42 * PX;
    /** The colors of the nitrogen (red, green; its blue is full): white with a blue note where it is dense, clear blue where it
     *  thins, a bluer mist at its blurred back (the user's wish, 2026-12-15: a wider white part, a bluer note). WaterSlashRender
     *  draws its cut in them. */
    static final float WHITE_R = 0.84f, WHITE_G = 0.94f, CLEAR_R = 0.62f, CLEAR_G = 0.84f, MIST_R = 0.45f, MIST_G = 0.72f;

    /** Where the nitrogen comes out, in the space of the left arm. */
    static Vector3f nozzle() {
        return new Vector3f(NOZZLE_X, NOZZLE_Y, NOZZLE_Z);
    }

    /** The same, on the narrower arm of a slim player (as onArm narrows it). */
    static Vector3f nozzle(boolean slim) {
        return slim ? new Vector3f((NOZZLE_X - PX) * 0.8f + 0.5f * PX, NOZZLE_Y, NOZZLE_Z) : nozzle();
    }

    private static boolean glows(int m) {
        return m >= CYAN && m <= EDGE;
    }

    static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    // ---- What the parts are doing: 0 to 1, from the time of the last act

    /** The railgun arm is raised: it charges, fires, comes down. */
    static float aiming(CyborgData d, float tick) {
        float c = d.since(Act.CHARGE, tick), s = d.since(Act.SHOT, tick);
        if (s >= 0 && s < 18) {
            return 1 - smooth((s - 9) / 9);
        }
        return c >= 0 && c < CyborgEffects.CHARGE + 6 && d.shorted == 0 ? smooth(c / 5) : 0;
    }

    /** Its charge (1: about to fire), its kick. */
    static float charge(CyborgData d, float tick) {
        float c = d.since(Act.CHARGE, tick), s = d.since(Act.SHOT, tick);
        return c >= 0 && c < CyborgEffects.CHARGE + 4 && !(s >= 0 && s <= c) ? MathHelper.clamp(c / CyborgEffects.CHARGE, 0, 1) : 0;
    }

    static float kick(CyborgData d, float tick) {
        float s = d.since(Act.SHOT, tick);
        return s < 0 || s > 14 ? 0 : s < 1.5f ? s / 1.5f : 1 - smooth((s - 1.5f) / 10);
    }

    /** Since when the blade of nitrogen turns (ticks; negative: the arm is only drawn back, or nothing). */
    private static float turning(CyborgData d, float tick) {
        float w = d.since(Act.WAVE, tick);
        return d.slash != null && w <= d.since(Act.WATER, tick) ? w : -1;
    }

    /** The left arm is raised for the blade of nitrogen. */
    static float watering(CyborgData d, float tick) {
        float t = d.since(Act.WATER, tick), w = turning(d, tick);
        if (t < 0 || t > 30) {
            return 0;
        }
        float down = w >= 0 ? w - CyborgEffects.WATER_TURN - 3 : t - CyborgEffects.WATER_READY - 8;
        return smooth(t / 2.5f) * (1 - smooth(down / 6));
    }

    /** The angle of the arm (and of the blade, while there is one) from the way he looks: positive on his left. */
    static float waterAngle(CyborgData d, float tick) {
        float w = turning(d, tick), part = w < 0 ? 0 : Math.min(d.slashEnd, WaterSlash.ease(w / CyborgEffects.WATER_TURN));
        return (float) WaterSlash.angle(part) + 0.40f * (1 - part) * (1 - part) * (w < 0 ? 1 : Math.max(0, 1 - w));
    }

    /** How much of the blade of nitrogen is there. */
    static float flow(CyborgData d, float tick) {
        float w = turning(d, tick);
        return w < 0 || w > CyborgEffects.WATER_TURN + 2 ? 0 : Math.min(1, Math.min(0.4f + w, (CyborgEffects.WATER_TURN + 2 - w) / 2));
    }

    /** Where the blade of nitrogen goes, in the world: along its plane, toward his right; its length: how fast (0 to 1). Only while
     *  there is one (waterTip). */
    static Vec3d waterMove(CyborgData d, float tick) {
        float x = MathHelper.clamp(turning(d, tick) / CyborgEffects.WATER_TURN, 0, 1), part = Math.min(d.slashEnd, WaterSlash.ease(x));
        float speed = part >= d.slashEnd ? 0 : 4 * x * (1 - x);
        return d.slash.toward(WaterSlash.angle(part) - Math.PI / 2).multiply(speed);
    }

    /** The end of the blade of nitrogen (null: there is none), in the world. */
    @Nullable
    static Vec3d waterTip(CyborgData d, float tick) {
        float w = turning(d, tick);
        if (d.slash == null || w < 0) {
            return null;
        }
        float part = Math.min(d.slashEnd, WaterSlash.ease(w / CyborgEffects.WATER_TURN));
        return d.slash.from().add(d.slash.toward(WaterSlash.angle(part)).multiply(EntityWaterSlash.reach(d.slashReach, part)));
    }

    /** The arm of the blade is raised; how far the blade has cut (0: drawn back on his left, 1: at the end, on his right). */
    static float slashing(CyborgData d, float tick) {
        float t = d.since(Act.SLASH, tick);
        return t < 0 || t > 20 ? 0 : t < 13 ? smooth(t / 4) : 1 - smooth((t - 13) / 7);
    }

    static float cut(CyborgData d, float tick) {
        float t = d.since(Act.SLASH, tick);
        return smooth((t - CyborgEffects.SLASH + 1) / 4);
    }

    /** 1: the blade lies folded against the arm. */
    static float folded(CyborgData d, float tick) {
        float t = d.since(Act.SLASH, tick);
        return t < 0 || t > 26 ? 1 : t < 18 ? 1 - smooth(t / 4) : smooth((t - 18) / 8);
    }

    // ---- Bones

    /**
     * Draws a bone in the current space, moved by m (null: not moved). glow: how much its lights shine (0: off, a dark glass of
     * their color; what is cold or ice stays seen); hot: they turn from blue to orange.
     */
    private static void bone(MatrixStack ms, VertexConsumerProvider vcp, String name, Matrix4f m, int light, float glow, float hot) {
        BoneModel model = BoneModel.get("cyborg_parts");
        if (model == null) {
            return;
        }
        Matrix4f[] w = new Matrix4f[model.names.length];
        w[model.bone(name)] = m == null ? new Matrix4f() : m;
        model.draw(ms, w, vcp.getBuffer(BODY), WHITE, k -> k < CYAN, true, true, light, OverlayTexture.DEFAULT_UV);
        for (int i = CYAN; i <= EDGE; ++i) {
            float k = i == COLD || i == ICE ? 0.6f + 0.4f * glow : 0.18f + 0.82f * glow;
            for (int j = 0; j < 3; ++j) {
                float c = LIGHTS[i][j];
                if (i == CYAN) {
                    c = MathHelper.lerp(hot, c, j == 0 ? 1.0f : j == 1 ? 0.80f : 0.45f);
                }
                TINTED[i][j] = Math.min(1, c * k);
            }
        }
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(SOLID));
        if (glow > 0.3f) {
            model.shine(ms, w, vc, TINTED, CyborgPartsRender::glows, false, true);
        } else {
            model.draw(ms, w, vc, TINTED, CyborgPartsRender::glows, false, true, light, OverlayTexture.DEFAULT_UV);
        }
        glass(ms, vcp, model, w, light);
    }

    /** Its glass: clear, a little blue. */
    private static void glass(MatrixStack ms, VertexConsumerProvider vcp, BoneModel model, Matrix4f[] w, int light) {
        VertexConsumer vc = null;
        for (BoneModel.Part part : model.parts) {
            if (part.material() != GLASS || w[part.bone()] == null) {
                continue;
            }
            if (vc == null) {
                vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(SOLID));
            }
            float[] v = part.vertices();
            ms.push();
            ms.multiplyPositionMatrix(w[part.bone()]);
            MatrixStack.Entry en = ms.peek();
            for (int k = 0; k < v.length; k += BoneModel.STRIDE) {
                vc.vertex(en, v[k], v[k + 1], v[k + 2]).color(0.72f, 0.88f, 1, 0.40f).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV)
                        .light(light).normal(en, v[k + 3], v[k + 4], v[k + 5]);
            }
            ms.pop();
        }
    }

    /** The space of a part of the body. */
    private static void enter(MatrixStack ms, ModelPart part) {
        ms.push();
        part.rotate(ms);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));
    }

    /** Widens (or narrows) what follows around a vertical axis (x, z: pixels). */
    private static void widen(MatrixStack ms, float x, float kx, float kz, float shift) {
        ms.translate((x + shift) * PX, 0, 0);
        ms.scale(kx, 1, kz);
        ms.translate(-x * PX, 0, 0);
    }

    private static float power(CyborgData d, PlayerEntity p, float tick) {
        return d.shorted == 0 ? 1 : MathHelper.sin(p.age * 2.7f + tick * 2.7f) > 0.6f ? 0.7f : 0;
    }

    private static boolean wears(PlayerEntity p, EquipmentSlot slot) {
        return !p.getEquippedStack(slot).isEmpty();
    }

    static boolean slim(AbstractClientPlayerEntity p) {
        return p.getSkinTextures().model() == SkinTextures.Model.SLIM;
    }

    // ---- An arm (third person, and the arms of the first person)

    /** What is on an arm, in the space of the player model. blade: with the blade of nitrogen (in the world: third person). */
    static void onArm(MatrixStack ms, VertexConsumerProvider vcp, int light, PlayerEntityModel<?> model, PlayerEntity p, CyborgData d,
                      float tick, boolean left, boolean slim, boolean armor, boolean blade) {
        CyborgPart part = d.get(left ? CyborgSlot.LEFT_ARM : CyborgSlot.RIGHT_ARM);
        boolean scales = d.has(CyborgPart.CHAMELEON_SKIN) && part != CyborgPart.RAILGUN_ARM && !armor;
        if (part == null && !scales) {
            return;
        }
        float power = power(d, p, tick);
        enter(ms, left ? model.leftArm : model.rightArm);
        float axis = left ? 1 : -1, k = armor ? 1.2f : 1;
        widen(ms, axis, (slim ? 0.8f : 1) * k, k, slim ? -axis * 0.5f : 0);
        if (part != null) {
            switch (part) {
                case RAILGUN_ARM -> {
                    float c = charge(d, tick), slide = Math.max(aiming(d, tick) * 2.2f * PX, 0) - kick(d, tick) * 2.6f * PX;
                    bone(ms, vcp, "railgun", null, light, 0, 0);
                    bone(ms, vcp, "rails", new Matrix4f().translation(0, -slide, 0), light, power * c, c);
                    if (c > 0.05f) {
                        arcs(ms, vcp, p.age + tick, c);
                    }
                }
                case MICROMANIPULATOR -> {
                    float out = MathHelper.lerp(tick, d.prevNeedles, d.needles);
                    bone(ms, vcp, "micro", null, light, power * (0.25f + 0.75f * out), 0);
                    bone(ms, vcp, "needles", new Matrix4f().translation(axis * PX, (1 - out) * 2.3f * PX, 0)
                            .rotateY(out * (p.age + tick) * 0.7f).translate(-axis * PX, 0, 0), light, 0, 0);
                }
                case WATER_CUTTER -> {
                    bone(ms, vcp, "cutter", null, light, power * Math.max(watering(d, tick), flow(d, tick)), 0);
                    float f = blade ? flow(d, tick) : 0;
                    Vec3d tip = f > 0 ? waterTip(d, tick) : null;
                    if (tip != null) {   // from its nozzle to the edge of its cut
                        Matrix4f back = new Matrix4f(ms.peek().getPositionMatrix()).invert();
                        Vec3d cam = MinecraftClient.getInstance().getEntityRenderDispatcher().camera.getPos();
                        waterBlade(ms, vcp, nozzle(), back.transformPosition(tip.subtract(cam).toVector3f()),
                                back.transformDirection(waterMove(d, tick).toVector3f()), back.transformPosition(new Vector3f()), f,
                                p.age + tick);
                    }
                }
                case ULTRASONIC_BLADE -> {
                    bone(ms, vcp, "sheath", null, light, 0, 0);
                    bone(ms, vcp, "blade", new Matrix4f().translation(HINGE_X, HINGE_Y, 0)
                            .rotateX((float) Math.PI * folded(d, tick)).translate(-HINGE_X, -HINGE_Y, 0), light, power * slashing(d, tick), 0);
                }
                default -> {}
            }
        }
        if (scales) {
            bone(ms, vcp, "scales_arm", left ? new Matrix4f().scaling(-1, 1, 1) : null, light, 0, 0);
        }
        ms.pop();
    }

    // ---- The whole body (third person)

    /** Everything, in the space of the player model (the one of the features of his renderer). */
    static void onBody(MatrixStack ms, VertexConsumerProvider vcp, int light, PlayerEntityModel<?> model, PlayerEntity p, CyborgData d,
                       float tick, boolean slim, boolean near) {
        boolean chest = wears(p, EquipmentSlot.CHEST);
        onArm(ms, vcp, light, model, p, d, tick, false, slim, chest, true);
        onArm(ms, vcp, light, model, p, d, tick, true, slim, chest, true);
        float power = power(d, p, tick);
        if (d.has(CyborgPart.SPRINT_LEGS)) {
            boolean armor = wears(p, EquipmentSlot.LEGS) || wears(p, EquipmentSlot.FEET);
            for (int s = 0; s < 2; ++s) {
                enter(ms, s == 0 ? model.rightLeg : model.leftLeg);
                if (armor) {
                    widen(ms, 0, 1.14f, 1.14f, 0);
                }
                bone(ms, vcp, "leg", s == 0 ? null : new Matrix4f().scaling(-1, 1, 1), light, 0, 0);
                ms.pop();
            }
        }
        boolean torso = d.has(CyborgPart.ARMORED_TORSO), arm = d.has(CyborgPart.CYBORG_ARM);
        if (torso || arm || d.has(CyborgPart.CRYOGENIC_HEART) || d.has(CyborgPart.CHAMELEON_SKIN)) {
            enter(ms, model.body);
            ms.push();
            if (chest) {
                widen(ms, 0, 1.10f, 1.20f, 0);
            }
            if (torso) {   // (its thin line: all is well)
                bone(ms, vcp, "torso", null, light, power * 0.55f, 0);
            } else if (d.has(CyborgPart.CHAMELEON_SKIN) && !chest) {
                bone(ms, vcp, "scales_back", null, light, 0, 0);
            }
            if (d.has(CyborgPart.CRYOGENIC_HEART)) {
                float beat = d.heart > 0 ? 0.25f : 0.75f + 0.25f * MathHelper.sin((p.age + tick) * 0.12f);
                bone(ms, vcp, "heart", torso ? new Matrix4f().translation(0, 0, 0.32f * PX) : null, light, power * beat, 0);
            }
            if (arm) {
                bone(ms, vcp, "mount", torso ? new Matrix4f().translation(0, 0, -0.3f * PX) : null, light, 0, 0);
            }
            ms.pop();
            if (arm) {
                CyborgArmRender.draw(ms, vcp, extraArm(p, d, tick, torso, chest), p.age + tick, near, light, OverlayTexture.DEFAULT_UV);
            }
            ms.pop();
        }
        head(ms, vcp, light, model, p, d, tick, power);
        if (d.has(CyborgPart.ULTRASONIC_BLADE)) {
            float t = d.since(Act.SLASH, tick);
            if (t > CyborgEffects.SLASH - 1 && t < CyborgEffects.SLASH + 7) {
                ms.push();
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));   // +y up, +z his front
                ms.translate(0, 0.14f, 0);
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p.getPitch(tick) * 0.6f));
                trail(ms, vcp, cut(d, tick), 64, -58, 0.8f, 2.7f, 0.7f * (1 - smooth((t - CyborgEffects.SLASH - 2) / 5)));
                ms.pop();
            }
        }
        if (d.frozen > 0) {
            ice(ms, vcp, light, Math.min(1, (CyborgEffects.FREEZE - d.frozen + tick) / 6));
        }
    }

    private static void head(MatrixStack ms, VertexConsumerProvider vcp, int light, PlayerEntityModel<?> model, PlayerEntity p,
                             CyborgData d, float tick, float power) {
        CyborgPart right = d.get(CyborgSlot.RIGHT_EYE), left = d.get(CyborgSlot.LEFT_EYE);
        boolean cooler = d.has(CyborgPart.BRAIN_COOLER);
        if (right == null && left == null && !cooler) {
            return;
        }
        enter(ms, model.head);
        if (cooler) {
            bone(ms, vcp, "cooler", null, light, 0, 0);
        }
        for (int s = 0; s < 2; ++s) {
            CyborgPart eye = s == 0 ? left : right;   // drawn for the left one
            if (eye == null) {
                continue;
            }
            float shine = power;   // (only when it is used: TOARU_STYLE.md, Cyborgs)
            if (eye == CyborgPart.NIGHT_VISION_EYE) {
                shine *= d.night ? 1 : 0;
            } else if (eye == CyborgPart.ECHO_FILTER_EYE) {
                float t = d.since(Act.ECHO, tick);
                shine *= t >= 0 && t < 80 ? 0.75f + 0.25f * MathHelper.cos(t * 0.8f) : 0;
            } else {
                shine *= 0.2f;
            }
            String name = eye == CyborgPart.NIGHT_VISION_EYE ? "night" : eye == CyborgPart.ECHO_FILTER_EYE ? "echo" : "iris";
            bone(ms, vcp, name, s == 0 ? null : new Matrix4f().scaling(-1, 1, 1), light, shine, 0);
            if (eye == CyborgPart.QUICK_IRIS && d.usable(eye)) {
                ms.push();
                ms.translate((s == 0 ? 2 : -2) * PX, 3.2f * PX, 12 * PX);
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));   // it faces him
                ms.scale(0.42f, 0.42f, 0.42f);
                hologram(ms, vcp, p);
                ms.pop();
            }
        }
        ms.pop();
    }

    // ---- The extra arm

    /** Its pose in the space of the body: at rest over his right shoulder; its palm turned to the one it aims at. It comes out of the
     *  socket of the mount (moved back by the armored torso, widened by a chestplate). */
    private static CyborgArmRender.Arm extraArm(PlayerEntity p, CyborgData d, float tick, boolean torso, boolean chest) {
        CyborgArmRender.Arm a = new CyborgArmRender.Arm();
        float t = p.age + tick, s = d.since(Act.LANCE, tick);
        float aim = d.shorted > 0 || s < 0 || s > 26 ? 0 : s < 15 ? smooth(s / 5) : 1 - smooth((s - 15) / 11);
        float back = s < CyborgEffects.AIM || s > 18 ? 0 : s < CyborgEffects.AIM + 1.5f ? (s - CyborgEffects.AIM) / 1.5f :
                1 - smooth((s - CyborgEffects.AIM - 1.5f) / 8);
        set(a.root, -2.2f * PX, -2.6f * PX, (torso ? -2.6f : -2.3f) * (chest ? 1.2f : 1) * PX);   // (inside its collar)
        set(a.out, -0.55f, 0.35f, -1);
        a.nozzle = true;
        a.seed = p.getId() * 1.7f;
        float sway = MathHelper.sin(t * 0.06f + a.seed);
        // at rest, or hanging down when it is short-circuited
        float hang = d.shorted > 0 ? Math.min(1, (CyborgEffects.SHORT - d.shorted + tick) / 8) : 0;
        float[] wrist = { -0.60f - 0.02f * sway, MathHelper.lerp(hang, 0.20f + 0.015f * sway, -0.62f), MathHelper.lerp(hang, 0.10f, -0.22f) };
        float[] palm = { 0.35f, MathHelper.lerp(hang, -0.9f, 0f), MathHelper.lerp(hang, 0.25f, -1f) };
        float[] fingers = { -0.10f, MathHelper.lerp(hang, -0.55f, -1f), MathHelper.lerp(hang, 1f, 0.1f) };
        float[] arrival = { 0.1f, MathHelper.lerp(hang, -0.45f, -1f), MathHelper.lerp(hang, 1f, 0.1f) };
        if (aim > 0) {
            Vec3d dir = target(p, d, tick);
            mix(wrist, aim, (float) (-0.62 + dir.x * (0.12 - 0.22 * back)), (float) (0.34 + dir.y * (0.14 - 0.22 * back)),
                    (float) (0.30 + dir.z * (0.14 - 0.22 * back)));
            mix(palm, aim, (float) dir.x, (float) dir.y, (float) dir.z);
            mix(fingers, aim, -0.15f, 1, 0);
            mix(arrival, aim, (float) dir.x * 0.3f, 1, (float) dir.z * 0.3f);
        }
        System.arraycopy(wrist, 0, a.wrist, 0, 3);
        System.arraycopy(palm, 0, a.palm, 0, 3);
        System.arraycopy(fingers, 0, a.fingers, 0, 3);
        System.arraycopy(arrival, 0, a.arrival, 0, 3);
        a.length = MathHelper.lerp(aim, 1.30f, 1.45f);
        return a;
    }

    private static void set(float[] v, float x, float y, float z) {
        v[0] = x;
        v[1] = y;
        v[2] = z;
    }

    private static void mix(float[] v, float k, float x, float y, float z) {
        v[0] = MathHelper.lerp(k, v[0], x);
        v[1] = MathHelper.lerp(k, v[1], y);
        v[2] = MathHelper.lerp(k, v[2], z);
    }

    /** Toward the one the extra arm aims at, in the space of his body. */
    private static Vec3d target(PlayerEntity p, CyborgData d, float tick) {
        Entity e = p.getWorld().getEntityById(d.arg(Act.LANCE));
        Vec3d dir = e == null ? p.getRotationVec(tick) :
                e.getLerpedPos(tick).add(0, e.getHeight() * 0.55, 0).subtract(CyborgEffects.palm(p)).normalize();
        double a = Math.toRadians(MathHelper.lerpAngleDegrees(tick, p.prevBodyYaw, p.bodyYaw)), s = Math.sin(a), c = Math.cos(a);
        return new Vec3d(dir.x * c + dir.z * s, dir.y, -dir.x * s + dir.z * c);
    }

    // ---- Effects

    private static void corner(MatrixStack.Entry en, VertexConsumer vc, double x, double y, double z, float r, float g, float b, float a) {
        vc.vertex(en, (float) x, (float) y, (float) z).color(r, g, b, a).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

    /** The blade of nitrogen, from the slit above the hand to its end: flat, in the plane where it turns, as wide as the slit where
     *  it comes out of it, wider beyond; white and sharp on the side it cuts toward, blurred behind by its speed (more at its end,
     *  which goes faster), pointed. A white line keeps it seen edge on, streaks run along its blur, a light along the slit, frost
     *  flies off its end. move: where it goes, its length how fast (0 to 1); eye: the camera; both in the space of ms. (Until
     *  2026-12-15 it was a jet of water torn by the air: the user wanted a blade rather than a fire hose, then a wider one, out of
     *  a slit above the hand.) */
    static void waterBlade(MatrixStack ms, VertexConsumerProvider vcp, Vector3f from, Vector3f to, Vector3f move, Vector3f eye,
                           float strength, float t) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID));
        MatrixStack.Entry en = ms.peek();
        Vec3d o = new Vec3d(from), dir = new Vec3d(to).subtract(o), cam = new Vec3d(eye), m = new Vec3d(move);
        double length = Math.min(dir.length(), WaterSlash.RANGE + 2);
        if (length < 0.05) {
            return;
        }
        dir = dir.normalize();
        Vec3d side = m.subtract(dir.multiply(m.dotProduct(dir)));
        double speed = Math.min(1, m.length());
        if (side.lengthSquared() < 1e-6) {   // (it doesn't move: any side across it)
            side = Math.abs(dir.y) < 0.9 ? dir.crossProduct(new Vec3d(0, 1, 0)) : dir.crossProduct(new Vec3d(1, 0, 0));
            speed = 0;
        }
        side = side.normalize();
        int n = Math.max(8, (int) (length * 8));
        float e = 0.95f * strength;
        for (int i = 0; i < n; ++i) {
            double s0 = length * i / n, s1 = length * (i + 1) / n, w0 = bladeHalf(s0, length), w1 = bladeHalf(s1, length);
            double b0 = back(s0, w0, speed), b1 = back(s1, w1, speed);
            // white from its cutting edge over most of its front half; clear blue toward its middle; its back, a blurred blue mist
            flat(en, vc, o, dir, side, s0, w0, WHITE_R, WHITE_G, e);
            flat(en, vc, o, dir, side, s0, w0 * 0.22, WHITE_R, WHITE_G, e * 0.95f);
            flat(en, vc, o, dir, side, s1, w1 * 0.22, WHITE_R, WHITE_G, e * 0.95f);
            flat(en, vc, o, dir, side, s1, w1, WHITE_R, WHITE_G, e);
            flat(en, vc, o, dir, side, s0, w0 * 0.22, WHITE_R, WHITE_G, e * 0.95f);
            flat(en, vc, o, dir, side, s0, 0, CLEAR_R, CLEAR_G, e * 0.7f);
            flat(en, vc, o, dir, side, s1, 0, CLEAR_R, CLEAR_G, e * 0.7f);
            flat(en, vc, o, dir, side, s1, w1 * 0.22, WHITE_R, WHITE_G, e * 0.95f);
            flat(en, vc, o, dir, side, s0, 0, CLEAR_R, CLEAR_G, e * 0.7f);
            flat(en, vc, o, dir, side, s0, b0, MIST_R, MIST_G, 0);
            flat(en, vc, o, dir, side, s1, b1, MIST_R, MIST_G, 0);
            flat(en, vc, o, dir, side, s1, 0, CLEAR_R, CLEAR_G, e * 0.7f);
            // seen edge on: a white line, a blue glow
            facing(en, vc, o, dir, cam, s0, s1, Math.min(w0 * 0.45, 0.03), Math.min(w1 * 0.45, 0.03), WHITE_R, WHITE_G, 0.9f * strength);
            facing(en, vc, o, dir, cam, s0, s1, w0 * 1.6, w1 * 1.6, MIST_R, MIST_G, 0.22f * strength);
        }
        for (int i = 0; i < 9; ++i) {   // streaks in its blur, running to its end
            float f = t * (0.30f + 0.12f * hash(i * 3 + 2)) + hash(i * 3 + 1), phase = f - MathHelper.floor(f);
            double s0 = phase * length * 0.9, s1 = Math.min(length, s0 + 0.5 + 0.5 * hash(i * 3)), k = 0.2 + 0.7 * hash(i * 5 + 7);
            double c0 = back(s0, bladeHalf(s0, length), speed) * k, c1 = back(s1, bladeHalf(s1, length), speed) * k;
            float a = 0.7f * strength * (float) speed * MathHelper.sin((float) Math.PI * phase);
            flat(en, vc, o, dir, side, s0, c0 * 0.94, WHITE_R, WHITE_G, 0);
            flat(en, vc, o, dir, side, s0, c0 * 1.06, WHITE_R, WHITE_G, 0);
            flat(en, vc, o, dir, side, s1, c1 * 1.06, WHITE_R, WHITE_G, a);
            flat(en, vc, o, dir, side, s1, c1 * 0.94, WHITE_R, WHITE_G, a);
        }
        for (int k = -2; k <= 2; ++k) {   // along the slit, where it leaves it
            glow(en, vc, o.add(dir.multiply(0.025)).add(side.multiply(SLIT * k * 0.42)), cam, 0.05, CLEAR_R, CLEAR_G, 0.6f * strength);
        }
        for (int i = 0; i < 10; ++i) {   // frost flying off its end
            float f = t * 0.25f + hash(i * 7 + 1), phase = f - MathHelper.floor(f);
            int life = MathHelper.floor(f) * 31 + i;
            double s = (0.86 + 0.14 * hash(life)) * length, turn = 2 * Math.PI * hash(life + 5), out = 0.02 + 0.16 * phase;
            Vec3d u = side, v = dir.crossProduct(side);
            double c = Math.cos(turn) * out, w = Math.sin(turn) * out, size = 0.009 * (1 - phase) + 0.003;
            double x = o.x + dir.x * s + u.x * c + v.x * w, y = o.y + dir.y * s + u.y * c + v.y * w - 0.05 * phase * phase,
                    z = o.z + dir.z * s + u.z * c + v.z * w;
            float a = 0.8f * strength * (1 - phase);
            for (int k = 0; k < 2; ++k) {   // two little crossed squares
                Vec3d p = k == 0 ? u : v, q = dir;
                corner(en, vc, x - p.x * size - q.x * size, y - p.y * size - q.y * size, z - p.z * size - q.z * size, 0.80f, 0.92f, 1, a);
                corner(en, vc, x + p.x * size - q.x * size, y + p.y * size - q.y * size, z + p.z * size - q.z * size, 0.80f, 0.92f, 1, a);
                corner(en, vc, x + p.x * size + q.x * size, y + p.y * size + q.y * size, z + p.z * size + q.z * size, 0.80f, 0.92f, 1, a);
                corner(en, vc, x - p.x * size + q.x * size, y - p.y * size + q.y * size, z - p.z * size + q.z * size, 0.80f, 0.92f, 1, a);
            }
        }
    }

    /** Half the width of the blade, s blocks from the slit (it is length long): as wide as the slit there, wider beyond, narrower
     *  toward its end, pointed. */
    private static double bladeHalf(double s, double length) {
        double x = Math.min(1, s / 1.2), grow = x * x * (3 - 2 * x);
        return (SLIT + 0.042 * grow) * (1 - 0.40 * s / length) * Math.min(1, (length - s) / Math.min(1.4, length * 0.2));
    }

    /** How far behind its middle its blur goes (negative: behind), s blocks from the nozzle. */
    private static double back(double s, double half, double speed) {
        return -(half * 1.6 + speed * 0.055 * s);
    }

    /** A corner on the flat of the blade: s along it, x across it (toward where it goes). */
    private static void flat(MatrixStack.Entry en, VertexConsumer vc, Vec3d o, Vec3d dir, Vec3d side, double s, double x, float red,
                             float green, float alpha) {
        corner(en, vc, o.x + dir.x * s + side.x * x, o.y + dir.y * s + side.y * x, o.z + dir.z * s + side.z * x, red, green, 1, alpha);
    }

    /** A piece of a line along the blade, which faces the camera. */
    private static void facing(MatrixStack.Entry en, VertexConsumer vc, Vec3d o, Vec3d dir, Vec3d cam, double s0, double s1, double h0,
                               double h1, float red, float green, float alpha) {
        Vec3d p = o.add(dir.multiply(s0)), q = o.add(dir.multiply(s1)), across = dir.crossProduct(cam.subtract(p.add(q).multiply(0.5)));
        double l = across.length();
        if (l < 1e-6) {
            return;
        }
        across = across.multiply(1 / l);
        corner(en, vc, p.x + across.x * h0, p.y + across.y * h0, p.z + across.z * h0, red, green, 1, alpha);
        corner(en, vc, p.x - across.x * h0, p.y - across.y * h0, p.z - across.z * h0, red, green, 1, alpha);
        corner(en, vc, q.x - across.x * h1, q.y - across.y * h1, q.z - across.z * h1, red, green, 1, alpha);
        corner(en, vc, q.x + across.x * h1, q.y + across.y * h1, q.z + across.z * h1, red, green, 1, alpha);
    }

    /** A round light that faces the camera, bright in its middle: eight triangles. */
    private static void glow(MatrixStack.Entry en, VertexConsumer vc, Vec3d c, Vec3d cam, double r, float red, float green, float alpha) {
        Vec3d view = cam.subtract(c);
        if (view.lengthSquared() < 1e-8) {
            return;
        }
        view = view.normalize();
        Vec3d u = (Math.abs(view.y) < 0.9 ? view.crossProduct(new Vec3d(0, 1, 0)) : view.crossProduct(new Vec3d(1, 0, 0))).normalize();
        Vec3d v = view.crossProduct(u);
        for (int i = 0; i < 8; ++i) {
            double a0 = Math.PI * i / 4, a1 = Math.PI * (i + 1) / 4;
            Vec3d p = c.add(u.multiply(Math.cos(a0) * r)).add(v.multiply(Math.sin(a0) * r)), q = c.add(u.multiply(Math.cos(a1) * r))
                    .add(v.multiply(Math.sin(a1) * r));
            corner(en, vc, c.x, c.y, c.z, red, green, 1, alpha);
            corner(en, vc, p.x, p.y, p.z, red, green, 1, 0);
            corner(en, vc, q.x, q.y, q.z, red, green, 1, 0);
            corner(en, vc, c.x, c.y, c.z, red, green, 1, alpha);
        }
    }

    /** The trail of the blade, in a space with +z in front, +x on his left: from an angle on his left to where it is (cut: 0 to 1). */
    static void trail(MatrixStack ms, VertexConsumerProvider vcp, float cut, float left, float right, float r0, float r1, float alpha) {
        if (alpha <= 0.01f || cut <= 0) {
            return;
        }
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID));
        MatrixStack.Entry en = ms.peek();
        int n = 22;
        double from = Math.toRadians(left), to = from + Math.toRadians(right - left) * cut;
        for (int i = 0; i < n; ++i) {
            double f0 = i / (double) n, f1 = (i + 1) / (double) n, a0 = MathHelper.lerp(f0, from, to), a1 = MathHelper.lerp(f1, from, to);
            float k0 = (float) (f0 * f0) * alpha, k1 = (float) (f1 * f1) * alpha;   // brighter near the blade
            double in0 = r1 - (r1 - r0) * (0.15 + 0.85 * f0), in1 = r1 - (r1 - r0) * (0.15 + 0.85 * f1);
            double y0 = 0.06 * Math.sin(a0), y1 = 0.06 * Math.sin(a1);
            corner(en, vc, Math.sin(a0) * in0, y0, Math.cos(a0) * in0, 1, 0.55f, 0.18f, k0 * 0.25f);
            corner(en, vc, Math.sin(a0) * r1, y0, Math.cos(a0) * r1, 1, 0.86f, 0.55f, k0);
            corner(en, vc, Math.sin(a1) * r1, y1, Math.cos(a1) * r1, 1, 0.86f, 0.55f, k1);
            corner(en, vc, Math.sin(a1) * in1, y1, Math.cos(a1) * in1, 1, 0.55f, 0.18f, k1 * 0.25f);
        }
    }

    /** Small arcs between the rails while the railgun arm charges (in the space of the right arm). */
    private static void arcs(MatrixStack ms, VertexConsumerProvider vcp, float t, float charge) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID));
        MatrixStack.Entry en = ms.peek();
        int frame = (int) (t * 0.8f), n = 1 + (int) (charge * 4);
        for (int k = 0; k < n; ++k) {
            float y = (-5 - 8.5f * hash(frame * 7 + k)) * PX, px = -1 - 0.9f, pz = 3.6f;
            for (int i = 1; i <= 5; ++i) {
                float x = -1 - 0.9f + 1.8f * i / 5f, z = 3.6f + (hash(frame * 13 + k * 5 + i) - 0.2f) * 1.6f, h = 0.10f * PX;
                corner(en, vc, px * PX, y - h, pz * PX, 1, 0.9f, 0.65f, 0.9f);
                corner(en, vc, px * PX, y + h, pz * PX, 1, 0.9f, 0.65f, 0.9f);
                corner(en, vc, x * PX, y + h, z * PX, 1, 0.9f, 0.65f, 0.9f);
                corner(en, vc, x * PX, y - h, z * PX, 1, 0.9f, 0.65f, 0.9f);
                px = x;
                pz = z;
            }
        }
    }

    private static float hash(int i) {
        double s = Math.sin(i * 12.9898 + 4.1) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    /** The block of ice around him while his heart keeps him frozen (in the space of the player model: +y down). */
    private static void ice(MatrixStack ms, VertexConsumerProvider vcp, int light, float grown) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(ICE_BLOCK));
        MatrixStack.Entry en = ms.peek();
        float x = 0.62f, z = 0.42f, bottom = 1.5f, top = MathHelper.lerp(smooth(grown), 1.4f, -0.66f);
        float[][] c = { { -x, -z }, { x, -z }, { x, z }, { -x, z } };
        for (int i = 0; i < 4; ++i) {
            float[] a = c[i], b = c[(i + 1) % 4];
            float nx = i == 1 ? 1 : i == 3 ? -1 : 0, nz = i == 0 ? -1 : i == 2 ? 1 : 0, w = i % 2 == 0 ? 2 * x : 2 * z, h = bottom - top;
            face(en, vc, light, nx, 0, nz, a[0], bottom, a[1], 0, h, b[0], bottom, b[1], w, h, b[0], top, b[1], w, 0, a[0], top, a[1], 0, 0);
        }
        face(en, vc, light, 0, -1, 0, -x, top, -z, 0, 0, x, top, -z, 2 * x, 0, x, top, z, 2 * x, 2 * z, -x, top, z, 0, 2 * z);
    }

    /** A rectangle: its normal, then four corners (x, y, z, u, v). */
    private static void face(MatrixStack.Entry en, VertexConsumer vc, int light, float nx, float ny, float nz, float... p) {
        for (int i = 0; i < 20; i += 5) {
            vc.vertex(en, p[i], p[i + 1], p[i + 2]).color(1f, 1f, 1f, 1f).texture(p[i + 3], p[i + 4]).overlay(OverlayTexture.DEFAULT_UV)
                    .light(light).normal(en, nx, ny, nz);
        }
    }

    /** The remote control projected by a Quick Iris while a skill of Mental Out is cast without the real one. */
    static void hologram(MatrixStack ms, VertexConsumerProvider vcp, PlayerEntity p) {
        RemoteState.State st = RemoteState.get(p);
        BoneModel m = BoneModel.get("remote_control");
        if (st == null || m == null || MentalOutHelper.remoteInHand(p)) {
            return;
        }
        double now = GameTimer.getTime(), after = now - Math.max(st.pressAt, st.releaseAt);
        float k = st.holding ? (float) Math.min(1, (now - st.holdAt) / 0.15) : after >= 0 && after < 0.6 ? (float) (1 - after / 0.6) : 0;
        if (k <= 0.02f) {
            return;
        }
        double lit = RemoteState.light(st, now);
        int c = RemoteState.colorOf(st.button);
        float flicker = 0.85f + 0.15f * MathHelper.sin((float) (now * 47));
        // a blue ghost, then its light: what is drawn on it, its edges, the button in use
        for (int pass = 0; pass < 2; ++pass) {
            VertexConsumer vc = vcp.getBuffer(pass == 0 ? RenderLayer.getEntityTranslucentEmissive(SOLID) : RenderLayer.getEyes(REMOTE));
            for (BoneModel.Part part : m.parts) {
                Vector3f pv = m.pivots[part.bone()];
                boolean button = m.names[part.bone()].equals(st.button) && lit > 0.05;
                float s = k * flicker, r = 0.35f, g = 0.95f, b = 1, a = 1;
                if (button) {
                    r = (c >> 16 & 255) / 255f;
                    g = (c >> 8 & 255) / 255f;
                    b = (c & 255) / 255f;
                }
                if (pass == 0) {
                    a = s * (button ? 0.35f + 0.55f * (float) lit : 0.22f);
                    r *= button ? 1 : 0.35f;
                    g *= button ? 1 : 0.75f;
                } else {
                    r *= s;
                    g *= s;
                    b *= s;
                }
                ms.push();
                ms.translate(pv.x, pv.y, pv.z);
                MatrixStack.Entry en = ms.peek();
                float[] v = part.vertices();
                for (int i = 0; i < v.length; i += BoneModel.STRIDE) {
                    vc.vertex(en, v[i], v[i + 1], v[i + 2]).color(r, g, b, a).texture(v[i + 6], v[i + 7]).overlay(OverlayTexture.DEFAULT_UV)
                            .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(en, v[i + 3], v[i + 4], v[i + 5]);
                }
                ms.pop();
            }
        }
    }

}
