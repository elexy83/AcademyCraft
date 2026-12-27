package cn.academy.robot.client;

import cn.academy.robot.EntityNetWrap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;

/** Client side of RobotEffects (client only). */
public final class RobotEffectsClient {

    private RobotEffectsClient() {}

    public static void netWrap(Entity target, int ticks) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null && target != null) {
            mc.world.spawnEntity(new EntityNetWrap(mc.world, target, ticks));
        }
    }

}
