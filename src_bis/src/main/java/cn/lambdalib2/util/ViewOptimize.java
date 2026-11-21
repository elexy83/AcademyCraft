package cn.lambdalib2.util;

import cn.lambdalib2.render.legacy.GL11;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Port of LambdaLib2 ViewOptimize (client only): offsets used to make effects come out of the player's hand.
 */
public class ViewOptimize {

    public interface IAssociatePlayer {
        PlayerEntity getPlayer();
    }

    private static final double
        fpOffsetX = -0.05,
        fpOffsetY = -0.25,
        fpOffsetZ = 0.2;

    private static final double
        tpOffsetX = 0.15,
        tpOffsetY = -0.8,
        tpOffsetZ = 0.23;

    public static void fixFirstPerson() {
        GL11.glTranslated(fpOffsetX, fpOffsetY, fpOffsetZ);
    }

    public static void fixThirdPerson() {
        GL11.glTranslated(tpOffsetX, tpOffsetY, tpOffsetZ);
    }

    public static void fix(IAssociatePlayer entity) {
        if (isFirstPerson(entity)) {
            fixFirstPerson();
        } else {
            fixThirdPerson();
        }
    }

    public static Vec3d getFixVector(IAssociatePlayer entity) {
        if (isFirstPerson(entity)) {
            return new Vec3d(fpOffsetX, fpOffsetY, fpOffsetZ);
        } else {
            return new Vec3d(tpOffsetX, tpOffsetY, tpOffsetZ);
        }
    }

    public static boolean isFirstPerson(IAssociatePlayer entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PlayerEntity clientPlayer = mc.player;
        return entity.getPlayer() == clientPlayer && mc.options.getPerspective().isFirstPerson();
    }

}
