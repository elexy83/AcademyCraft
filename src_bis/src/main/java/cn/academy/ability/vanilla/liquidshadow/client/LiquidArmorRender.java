package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.ability.vanilla.liquidshadow.item.LiquidItems;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;

/**
 * Draws the armor of Liquid Armor (client only): the cast plates of the sheet (3A, finish B; LiquidModel), each on the
 * part of the wearer's model it follows. The chestplate is the cuirass, the pauldrons and the bracers; the leggings
 * the belt; the boots the greaves; the helmet the open helm of its own sheet (B, POWER_DESIGN.md § 7.8: sheet 3A left
 * the head bare, and the helmet showed nothing). Just made (LiquidItems#markFormed), the liquid climbs from the right
 * hand and the pieces set one by one on the five attacks of their sound (2C): bracers, pauldrons and helmet, cuirass,
 * belt, greaves. The helmet fits the head, so the hat layer of the skin is hidden under it once it is set (hidesHat,
 * PlayerEntityRendererMixin). The glint of enchanted pieces stays, in its own buffer.
 */
public final class LiquidArmorRender implements ArmorRenderer {

    private static final int BODY = 0, ARM_R = 1, ARM_L = 2, LEG_R = 3, LEG_L = 4, HEAD = 5;
    /** The pivots of the parts of the player model (pixels). */
    private static final double[][] PIVOT = { { 0, 0, 0 }, { -5, 2, 0 }, { 5, 2, 0 }, { -1.9, 12, 0 }, { 1.9, 12, 0 },
            { 0, 0, 0 } };
    /** When the helmet sets (s): with the pauldrons, the second attack of the sound. */
    private static final double HELMET_LOCK = 0.58;
    /** The right hand, in the frame of the right arm (blocks; x left, y down, z back). */
    private static final double[] HAND = { -0.0625, 0.6, 0 };
    /** Seconds after the armor was made: the liquid shows at the hand from BALL_FROM until LAST (the greaves). */
    private static final double BALL_FROM = 0.05, LAST = 0.88, TRAVEL = 0.4;
    private static final EquipmentSlot[] FORM_ORDER = { EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.HEAD };

    /** A piece: its model, its part, its slot, when it sets (s), the liquid it sets from (centre, radii; its part's frame). */
    private record Piece(String model, int part, EquipmentSlot slot, double lock, double[] c, double[] r) {
    }

    private static final Piece[] PIECES = {
            piece("armour_bracer_r", ARM_R, EquipmentSlot.CHEST, 0.50, -0.375, 0.93, 0.19, 0.19, 0.13),
            piece("armour_bracer_l", ARM_L, EquipmentSlot.CHEST, 0.50, 0.375, 0.93, 0.19, 0.19, 0.13),
            piece("armour_pauldron_r", ARM_R, EquipmentSlot.CHEST, 0.58, -0.40, 1.47, 0.19, 0.17, 0.11),
            piece("armour_pauldron_l", ARM_L, EquipmentSlot.CHEST, 0.58, 0.40, 1.47, 0.19, 0.17, 0.11),
            piece("armour_cuirass", BODY, EquipmentSlot.CHEST, 0.68, 0, 1.12, 0.36, 0.2, 0.36),
            piece("armour_belt", BODY, EquipmentSlot.LEGS, 0.77, 0, 0.755, 0.37, 0.22, 0.05),
            piece("armour_greave_r", LEG_R, EquipmentSlot.FEET, 0.88, -0.125, 0.29, 0.18, 0.18, 0.19),
            piece("armour_greave_l", LEG_L, EquipmentSlot.FEET, 0.88, 0.125, 0.29, 0.18, 0.18, 0.19),
            piece("armour_helmet", HEAD, EquipmentSlot.HEAD, HELMET_LOCK, 0, 1.80, 0.31, 0.31, 0.29),
    };

    /** Whether the helmet worn hides the hat layer of the skin, which would show through it: once it is set. */
    public static boolean hidesHat(ItemStack stack) {
        if (!stack.isOf(LiquidItems.LIQUID_HELMET)) {
            return false;
        }
        double t = LiquidItemRender.age(stack);
        return t < 0 || t >= HELMET_LOCK;
    }

    /** A piece whose liquid is centred at (x, 0, z) of the sheet's player (x left, z up from the feet; blocks). */
    private static Piece piece(String model, int part, EquipmentSlot slot, double lock, double x, double z, double rx,
                               double ry, double rz) {
        double[] c = { x - PIVOT[part][0] / 16, 1.5 - PIVOT[part][1] / 16 - z, 0 };
        return new Piece(model, part, slot, lock, c, new double[] { rx, ry, rz });
    }

    private final LiquidModel.Pose identity = new LiquidModel.Pose();
    private final Quaternionf q = new Quaternionf();
    private final Vector3f v = new Vector3f();
    private final double[] chainR = new double[6];

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, ItemStack stack, LivingEntity entity,
                       EquipmentSlot slot, int light, BipedEntityModel<LivingEntity> model) {
        LiquidMetal.refreshView();
        VertexConsumer vc = vcp.getBuffer(LiquidMetal.LAYER_CULL);
        VertexConsumer glint = stack.hasGlint() ? vcp.getBuffer(RenderLayer.getArmorEntityGlint()) : null;
        double dist = MinecraftClient.getInstance().gameRenderer.getCamera().getPos().distanceTo(entity.getPos());
        double outline = LiquidMetal.outlineWidth(dist);
        double t = LiquidItemRender.age(stack);
        MatrixStack.Entry root = ms.peek();
        LiquidShapes.Sink liquid = null;
        for (Piece p : PIECES) {
            if (p.slot != slot) {
                continue;
            }
            ModelPart part = part(model, p.part);
            if (t < 0 || t >= p.lock) {
                LiquidModel m = LiquidModel.get(p.model);
                if (m == null) {
                    continue;
                }
                ms.push();
                part.rotate(ms);
                MatrixStack.Entry en = ms.peek();
                m.draw(vc, en.getPositionMatrix(), en.getNormalMatrix(), light, false, outline, identity, null, 1, 1, 1);
                if (glint != null) {
                    m.draw(glint, en.getPositionMatrix(), en.getNormalMatrix(), light, false, 0, identity, null, 1, 1, 1);
                }
                ms.pop();
                continue;
            }
            // still liquid: running from the hand to its place, swelling to its size
            double g = LiquidForms.ease((t - (p.lock - TRAVEL)) / TRAVEL);
            if (g <= 0) {
                continue;
            }
            if (liquid == null) {
                liquid = sink(vc, root, light, outline);
            }
            double[] h = toRoot(model.rightArm, HAND), c = toRoot(part, p.c);
            double k = LiquidForms.ease(g * 1.3), f = 0.35 + 0.6 * g;
            double[] at = { h[0] + (c[0] - h[0]) * k, h[1] + (c[1] - h[1]) * k, h[2] + (c[2] - h[2]) * k };
            LiquidShapes.blob(liquid, at, p.r[0] * f, p.r[1] * f, p.r[2] * f, axis(part, 1, 0, 0), axis(part, 0, 0, 1));
            Arrays.fill(chainR, 0.03 * (1 - g) + 0.012);
            LiquidShapes.chain(liquid, h, at, chainR, chainR.length);
        }
        // the liquid gathered in the hand, while the pieces set (drawn once, by the first piece still setting)
        if (t >= BALL_FROM && t < LAST && slot == firstForming(entity)) {
            if (liquid == null) {
                liquid = sink(vc, root, light, outline);
            }
            LiquidShapes.ball(liquid, toRoot(model.rightArm, HAND), 0.06);
        }
    }

    private static LiquidShapes.Sink sink(VertexConsumer vc, MatrixStack.Entry en, int light, double outline) {
        return LiquidMetal.sink(vc, new Matrix4f(en.getPositionMatrix()), new Matrix3f(en.getNormalMatrix()), light, outline);
    }

    /** The first slot whose liquid armor is still setting, null if none. */
    private static EquipmentSlot firstForming(LivingEntity e) {
        for (EquipmentSlot s : FORM_ORDER) {
            ItemStack st = e.getEquippedStack(s);
            if (LiquidItems.isLiquidArmor(st)) {
                double a = LiquidItemRender.age(st);
                if (a >= 0 && a < LAST) {
                    return s;
                }
            }
        }
        return null;
    }

    private static ModelPart part(BipedEntityModel<LivingEntity> m, int part) {
        return switch (part) {
            case ARM_R -> m.rightArm;
            case ARM_L -> m.leftArm;
            case LEG_R -> m.rightLeg;
            case LEG_L -> m.leftLeg;
            case HEAD -> m.head;
            default -> m.body;
        };
    }

    /** A point of a part's frame in the model's (ModelPart#rotate: its pivot, then its turns). */
    private double[] toRoot(ModelPart part, double[] p) {
        q.rotationZYX(part.roll, part.yaw, part.pitch);
        v.set((float) p[0], (float) p[1], (float) p[2]);
        q.transform(v);
        return new double[] { part.pivotX / 16 + v.x, part.pivotY / 16 + v.y, part.pivotZ / 16 + v.z };
    }

    /** An axis of a part's frame in the model's. */
    private double[] axis(ModelPart part, float x, float y, float z) {
        q.rotationZYX(part.roll, part.yaw, part.pitch);
        v.set(x, y, z);
        q.transform(v);
        return new double[] { v.x, v.y, v.z };
    }

}
