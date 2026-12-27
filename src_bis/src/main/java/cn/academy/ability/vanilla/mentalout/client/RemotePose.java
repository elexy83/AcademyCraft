package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.ACItems;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;

/**
 * The arm that points the remote at the target and clicks it, seen in third person (client only; POWER_DESIGN.md
 * § 11.7, the approved clips' gesture: tools/mentalout/animatic.py, player): raised forward where the player looks, 6°
 * toward the body and 6° below the look, dipped 8° by the click. RemoteControlItemRender turns the remote with it.
 * After the vanilla pose (BipedEntityModelMixin); first person: RemoteHand.
 */
public final class RemotePose {

    private RemotePose() {}

    public static void apply(PlayerEntity player, BipedEntityModel<?> model) {
        RemoteState.State s = RemoteState.get(player);
        if (s == null) {
            return;
        }
        double[] g = RemoteState.arm(s, GameTimer.getTime());
        float r = (float) g[0];
        if (r <= 1e-3f) {
            return;
        }
        Arm arm = gesturingArm(player);
        if (arm != null) {
            pose(model, arm, r, g[1]);
        }
    }

    /** The arm raised by raised (0 to 1) toward where the head looks, dipped by press (0 to 1). */
    public static void pose(BipedEntityModel<?> model, Arm arm, double raised, double press) {
        ModelPart part = arm == Arm.RIGHT ? model.rightArm : model.leftArm;
        int side = arm == Arm.RIGHT ? 1 : -1;
        float r = (float) raised;
        float pitch = (float) Math.toRadians(-84 + 8 * press) + model.head.pitch;
        float yaw = (float) Math.toRadians(-6 * side) + model.head.yaw;
        part.pitch += (pitch - part.pitch) * r;
        part.yaw += (yaw - part.yaw) * r;
        part.roll -= part.roll * r;
    }

    /** The arm whose hand holds the remote that clicks (the main hand's first), or null. */
    static Arm gesturingArm(PlayerEntity player) {
        if (player.getMainHandStack().isOf(ACItems.remote_control)) {
            return player.getMainArm();
        }
        if (player.getOffHandStack().isOf(ACItems.remote_control)) {
            return player.getMainArm().getOpposite();
        }
        return null;
    }

    /** The stack of the hand that clicks. */
    static ItemStack gesturingStack(PlayerEntity player) {
        return player.getMainHandStack().isOf(ACItems.remote_control) ? player.getMainHandStack() :
                player.getOffHandStack();
    }

}
