package cn.lambdalib2.input;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Port of LambdaLib2 KeyHandler (client only).
 */
public class KeyHandler {

    public void onKeyDown() {}

    public void onKeyUp() {}

    /**
     * This happens when the KeyBinding is a non-global one,
     * and player opens any GUI or jumps out of the game.
     */
    public void onKeyAbort() {}

    public void onKeyTick() {}

    protected MinecraftClient getMC() {
        return MinecraftClient.getInstance();
    }

    protected PlayerEntity getPlayer() {
        return getMC().player;
    }

}
