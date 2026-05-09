package cn.academy.ability.context;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side runtime that maps key IDs to KeyDelegates.
 *
 * Port notes:
 * - Original was backed by LambdaLib2's CGUI key input system.
 * - Now a simple map of keyID → KeyDelegate, ticked by the client each frame.
 * - Key IDs correspond to slot positions in the player's preset.
 */
@Environment(EnvType.CLIENT)
public class ClientRuntime {

    private static ClientRuntime INSTANCE;

    public static ClientRuntime instance() {
        if (INSTANCE == null) INSTANCE = new ClientRuntime();
        return INSTANCE;
    }

    private final Map<Integer, KeyDelegate> keyMap = new HashMap<>();

    private ClientRuntime() {}

    public void addKey(int keyID, KeyDelegate delegate) {
        keyMap.put(keyID, delegate);
    }

    public void removeKey(int keyID) {
        keyMap.remove(keyID);
    }

    public KeyDelegate getDelegate(int keyID) {
        return keyMap.get(keyID);
    }

    public Map<Integer, KeyDelegate> getKeyMap() {
        return keyMap;
    }

    public void clear() {
        keyMap.clear();
    }

    /** Called each client tick when ability is active. */
    public void tick() {
        // Ticking is handled by KeyDelegateHelper which listens to key events
    }
}
