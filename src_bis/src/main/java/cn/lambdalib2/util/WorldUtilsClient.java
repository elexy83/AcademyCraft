package cn.lambdalib2.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;

final class WorldUtilsClient {
    private WorldUtilsClient() {}

    static boolean worldValidC(World world) {
        return MinecraftClient.getInstance().world == world;
    }
}
