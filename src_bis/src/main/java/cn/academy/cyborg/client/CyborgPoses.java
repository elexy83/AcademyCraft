package cn.academy.cyborg.client;

import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.CyborgSlot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The arms of a player using his cyborg parts, seen from outside (client only, from BipedEntityModelMixin). */
public final class CyborgPoses {

    private CyborgPoses() {}

    private static final float HALF = (float) Math.PI / 2;

    public static void apply(PlayerEntity p, BipedEntityModel<?> m) {
        CyborgData d = CyborgData.find(p);
        if (d == null || !d.any() || CyborgHands.drawing()) {
            return;
        }
        float tick = MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true);
        if (d.has(CyborgPart.RAILGUN_ARM)) {
            float k = CyborgPartsRender.aiming(d, tick), kick = CyborgPartsRender.kick(d, tick);
            blend(m.rightArm, k, m.head.pitch - HALF - 0.30f * kick, m.head.yaw - 0.04f, 0);
        }
        if (d.has(CyborgPart.WATER_CUTTER)) {
            // straight, in the plane of the cut, from his left to his right; his palm down, the slit on the back of his hand flat
            float k = CyborgPartsRender.watering(d, tick), a = CyborgPartsRender.waterAngle(d, tick);
            blend(m.leftArm, k, m.head.pitch * MathHelper.cos(a) - HALF - 0.07f * MathHelper.sin(a), m.head.yaw - a, 0);
            spin(m.leftArm, k * HALF);
        }
        if (d.has(CyborgPart.ULTRASONIC_BLADE)) {
            float k = CyborgPartsRender.slashing(d, tick), cut = CyborgPartsRender.cut(d, tick);
            // raised on his left, the flat of the blade up, then swept to his right
            blend(m.leftArm, k, -MathHelper.lerp(cut, 0.42f, 2.50f) - m.head.yaw * 0.5f, m.head.pitch * 0.6f, -HALF);
        }
        if (d.shorted > 0) {   // they hang, and jerk
            float j = MathHelper.sin((p.age + tick) * 2.9f) * 0.10f;
            if (d.get(CyborgSlot.RIGHT_ARM) != null) {
                blend(m.rightArm, 0.8f, 0.10f + j, 0, 0.06f);
            }
            if (d.get(CyborgSlot.LEFT_ARM) != null) {
                blend(m.leftArm, 0.8f, 0.10f - j, 0, -0.06f);
            }
        }
    }

    /** Turns an arm around its length (the game turns it by roll, yaw, then pitch: the same turn, then this one, in those three). */
    private static void spin(ModelPart arm, float angle) {
        if (angle != 0) {
            Vector3f e = new Quaternionf().rotationZYX(arm.roll, arm.yaw, arm.pitch).rotateY(angle).getEulerAnglesZYX(new Vector3f());
            arm.pitch = e.x;
            arm.yaw = e.y;
            arm.roll = e.z;
        }
    }

    private static void blend(ModelPart arm, float k, float pitch, float yaw, float roll) {
        if (k > 0) {
            arm.pitch = MathHelper.lerp(k, arm.pitch, pitch);
            arm.yaw = MathHelper.lerp(k, arm.yaw, yaw);
            arm.roll = MathHelper.lerp(k, arm.roll, roll);
        }
    }

}
