package cn.academy.ability.context;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Handles key events for a skill slot in the preset.
 *
 * Port notes:
 * - Original extended cn.lambdalib2.cgui.component.KeyInput-like system.
 * - Now standalone; registered with ClientRuntime.addKey().
 */
@Environment(EnvType.CLIENT)
public abstract class KeyDelegate {

    public enum DelegateState { IDLE, ACTIVE, CHARGE }

    public abstract void onKeyDown();
    public abstract void onKeyTick();
    public abstract void onKeyUp();
    public abstract void onKeyAbort();
    public abstract DelegateState getState();
    public abstract Identifier getIcon();

    protected PlayerEntity getPlayer() {
        return MinecraftClient.getInstance().player;
    }
}
