package cn.lambdalib2.util;

import net.minecraft.client.MinecraftClient;

final class GameTimerClient {
    private GameTimerClient() {}

    static boolean isGamePaused() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc != null && mc.isPaused();
    }
}
