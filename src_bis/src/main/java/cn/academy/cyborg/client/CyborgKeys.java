package cn.academy.cyborg.client;

import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.CyborgSlot;
import cn.academy.cyborg.ItemCyborgPart;
import cn.academy.util.ACKeyManager;
import cn.academy.util.RegACKeyHandler;
import cn.lambdalib2.input.KeyHandler;
import cn.lambdalib2.input.KeyManager;
import cn.lambdalib2.util.ControlOverrider;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The keys of the cyborg parts (client only): one for each arm, one for each eye, changed like the other keys of AC in the
 * settings app of the data terminal. While the ability mode is on, a skill on the same key goes first.
 */
public final class CyborgKeys {

    private CyborgKeys() {}

    private static final class Key extends KeyHandler {

        private final CyborgSlot slot;

        private Key(CyborgSlot slot) {
            this.slot = slot;
        }

        @Override
        public void onKeyDown() {
            CyborgPart part = CyborgData.get(getPlayer()).get(slot);
            if (part != null && active(part) && !ControlOverrider.isBlocked(ACKeyManager.instance.getKeyID(this))) {
                CyborgData.get(getPlayer()).use(slot);
            }
        }
    }

    @RegACKeyHandler(name = "cyborg_right_arm", keyID = GLFW.GLFW_KEY_G, comment = "Uses the cyborg part of the right arm")
    public static final KeyHandler RIGHT_ARM = new Key(CyborgSlot.RIGHT_ARM);

    @RegACKeyHandler(name = "cyborg_left_arm", keyID = GLFW.GLFW_KEY_H, comment = "Uses the cyborg part of the left arm")
    public static final KeyHandler LEFT_ARM = new Key(CyborgSlot.LEFT_ARM);

    @RegACKeyHandler(name = "cyborg_right_eye", keyID = GLFW.GLFW_KEY_J, comment = "Uses the cyborg part of the right eye")
    public static final KeyHandler RIGHT_EYE = new Key(CyborgSlot.RIGHT_EYE);

    @RegACKeyHandler(name = "cyborg_left_eye", keyID = GLFW.GLFW_KEY_K, comment = "Uses the cyborg part of the left eye")
    public static final KeyHandler LEFT_EYE = new Key(CyborgSlot.LEFT_EYE);

    private static final Map<CyborgSlot, KeyHandler> KEYS = Map.of(CyborgSlot.RIGHT_ARM, RIGHT_ARM, CyborgSlot.LEFT_ARM, LEFT_ARM,
            CyborgSlot.RIGHT_EYE, RIGHT_EYE, CyborgSlot.LEFT_EYE, LEFT_EYE);
    /** Their names, last read on the game's thread. */
    private static final Map<CyborgSlot, String> NAMES = new ConcurrentHashMap<>(Map.of(CyborgSlot.RIGHT_ARM, "G",
            CyborgSlot.LEFT_ARM, "H", CyborgSlot.RIGHT_EYE, "J", CyborgSlot.LEFT_EYE, "K"));

    /** The parts that a key uses; the others work by themselves. */
    static boolean active(CyborgPart part) {
        return switch (part) {
            case RAILGUN_ARM, WATER_CUTTER, ULTRASONIC_BLADE, NIGHT_VISION_EYE, ECHO_FILTER_EYE -> true;
            default -> false;
        };
    }

    static void init() {
        RegACKeyHandler.Impl.register(CyborgKeys.class);
        ItemCyborgPart.keyNames = CyborgKeys::name;
    }

    /** GLFW only names keys on the game's thread, but the creative search reads the tooltips on another one. */
    static String name(CyborgSlot slot) {
        KeyHandler key = KEYS.get(slot);
        if (key == null) {
            return "";
        }
        if (MinecraftClient.getInstance().isOnThread()) {
            NAMES.put(slot, KeyManager.getKeyName(ACKeyManager.instance.getKeyID(key)));
        }
        return NAMES.get(slot);
    }

}
