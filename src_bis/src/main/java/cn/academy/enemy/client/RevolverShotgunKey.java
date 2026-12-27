package cn.academy.enemy.client;

import cn.academy.enemy.ItemRevolverShotgun;
import cn.academy.util.ACKeyManager;
import cn.academy.util.RegACKeyHandler;
import cn.lambdalib2.input.KeyHandler;
import cn.lambdalib2.input.KeyManager;
import cn.lambdalib2.util.ControlOverrider;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/**
 * The key that reloads the anti-barrier revolver shotgun held, at any time (client only): R by default, changed like
 * the other keys of AC in the settings app of the data terminal. While the ability mode is on, a skill on the same
 * key goes first, as it does over the game's own keys (see ControlOverrider).
 */
public final class RevolverShotgunKey {

    private RevolverShotgunKey() {}

    @RegACKeyHandler(name = "reload_shotgun", keyID = GLFW.GLFW_KEY_R, comment = "Reloads the revolver shotgun held")
    public static final KeyHandler HANDLER = new KeyHandler() {
        @Override
        public void onKeyDown() {
            if (!ControlOverrider.isBlocked(ACKeyManager.instance.getKeyID(this))) {
                ItemRevolverShotgun.reloadHeld(getPlayer());
            }
        }
    };

    /** The name of the key, last read on the game's thread. */
    private static volatile String keyName = "R";

    static void init() {
        RegACKeyHandler.Impl.register(RevolverShotgunKey.class);
        ItemRevolverShotgun.reloadKeyName = RevolverShotgunKey::keyName;
    }

    /** GLFW only names keys on the game's thread, but the creative search reads the tooltips on another one. */
    private static String keyName() {
        if (MinecraftClient.getInstance().isOnThread()) {
            keyName = KeyManager.getKeyName(ACKeyManager.instance.getKeyID(HANDLER));
        }
        return keyName;
    }

}
