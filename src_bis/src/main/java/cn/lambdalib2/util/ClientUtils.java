package cn.lambdalib2.util;

import cn.lambdalib2.auxgui.AuxGuiHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * Port of LambdaLib2 ClientUtils (client only).
 */
public class ClientUtils {

    /**
     * @return whether the player is playing the client game and isn't opening any GUI.
     */
    public static boolean isPlayerInGame() {
        PlayerEntity player = MinecraftClient.getInstance().player;
        return player != null && MinecraftClient.getInstance().currentScreen == null && !AuxGuiHandler.hasForegroundGui();
    }

    public static boolean isInWorld() {
        return MinecraftClient.getInstance().player != null;
    }

    public static boolean isPlayerPlaying() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && !mc.isPaused();
    }

    /**
     * Quick alias for playing static sound
     */
    public static void playSound(Identifier src, float pitch) {
        MinecraftClient.getInstance().getSoundManager().play(
            PositionedSoundInstance.master(SoundEvent.of(src), pitch));
    }

    public static String getClipboardContent() {
        return MinecraftClient.getInstance().keyboard.getClipboard();
    }

    public static void setClipboardContent(String content) {
        MinecraftClient.getInstance().keyboard.setClipboard(content);
    }

}
