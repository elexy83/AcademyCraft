package cn.lambdalib2.input;

import cn.lambdalib2.config.Configuration;
import cn.lambdalib2.config.Property;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.TickEvent.ClientTickEvent;
import cn.lambdalib2.event.forge.TickEvent.Phase;
import cn.lambdalib2.util.ClientUtils;
import cn.lambdalib2.util.Debug;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;

/**
 * Port of LambdaLib2 KeyManager (client only).
 * <p>
 * Key IDs: positive values are GLFW keyboard key codes (they were LWJGL2 Keyboard codes in 1.12),
 * mouse buttons are {@code -100 + button} exactly like the original.
 */
public class KeyManager {

    /**
     * The most commonly used KeyManager. Use this if you don't want to use any config on keys.
     */
    public static final KeyManager dynamic = new KeyManager();

    public static final int
        MOUSE_LEFT = -100, MOUSE_MIDDLE = -98, MOUSE_RIGHT = -99,
        MWHEELDOWN = -50, MWHEELUP = -49;

    public static String getKeyName(int keyid) {
        if (keyid >= 0) {
            return getKeyboardKeyName(keyid);
        } else {
            int button = keyid + 100;
            if (button < 0 || button > GLFW.GLFW_MOUSE_BUTTON_LAST) {
                return "undefined";
            }
            // LWJGL2 Mouse.getButtonName
            return "BUTTON" + button;
        }
    }

    /**
     * LWJGL2's Keyboard.getKeyName naming (upper case letters, LCONTROL, LMENU, RETURN...) for a GLFW key code.
     */
    public static String getKeyboardKeyName(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT_CONTROL: return "LCONTROL";
            case GLFW.GLFW_KEY_RIGHT_CONTROL: return "RCONTROL";
            case GLFW.GLFW_KEY_LEFT_SHIFT: return "LSHIFT";
            case GLFW.GLFW_KEY_RIGHT_SHIFT: return "RSHIFT";
            case GLFW.GLFW_KEY_LEFT_ALT: return "LMENU";
            case GLFW.GLFW_KEY_RIGHT_ALT: return "RMENU";
            case GLFW.GLFW_KEY_LEFT_SUPER: return "LMETA";
            case GLFW.GLFW_KEY_RIGHT_SUPER: return "RMETA";
            case GLFW.GLFW_KEY_SPACE: return "SPACE";
            case GLFW.GLFW_KEY_TAB: return "TAB";
            case GLFW.GLFW_KEY_CAPS_LOCK: return "CAPITAL";
            case GLFW.GLFW_KEY_ENTER: return "RETURN";
            case GLFW.GLFW_KEY_BACKSPACE: return "BACK";
            case GLFW.GLFW_KEY_ESCAPE: return "ESCAPE";
            case GLFW.GLFW_KEY_UP: return "UP";
            case GLFW.GLFW_KEY_DOWN: return "DOWN";
            case GLFW.GLFW_KEY_LEFT: return "LEFT";
            case GLFW.GLFW_KEY_RIGHT: return "RIGHT";
            case GLFW.GLFW_KEY_INSERT: return "INSERT";
            case GLFW.GLFW_KEY_DELETE: return "DELETE";
            case GLFW.GLFW_KEY_HOME: return "HOME";
            case GLFW.GLFW_KEY_END: return "END";
            case GLFW.GLFW_KEY_PAGE_UP: return "PRIOR";
            case GLFW.GLFW_KEY_PAGE_DOWN: return "NEXT";
            case GLFW.GLFW_KEY_GRAVE_ACCENT: return "GRAVE";
            default:
                break;
        }
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) {
            return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        }
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
            return "NUMPAD" + (key - GLFW.GLFW_KEY_KP_0);
        }
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null && !name.isEmpty()) {
            return name.toUpperCase();
        }
        return "undefined";
    }

    public static boolean getKeyDown(int keyID) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long handle = mc.getWindow().getHandle();
        if (keyID > 0) {
            return InputUtil.isKeyPressed(handle, keyID);
        }
        int button = keyID + 100;
        if (button < 0 || button > GLFW.GLFW_MOUSE_BUTTON_LAST) {
            return false;
        }
        return GLFW.glfwGetMouseButton(handle, button) == GLFW.GLFW_PRESS;
    }

    private boolean active = true;
    private int _anonymousHandlerCount = 0;

    private final Map<String, KeyHandlerState> _bindingMap = new HashMap<>();

    public KeyManager() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public int getKeyID(KeyHandler handler) {
        KeyHandlerState kb = getKeyBinding(handler);
        return kb == null ? -1 : kb.keyID;
    }

    public void addKeyHandler(int keyID, KeyHandler handler) {
        addKeyHandler(keyID, false, handler);
    }

    public void addKeyHandler(int keyID, boolean global, KeyHandler handler) {
        Debug.require(getConfig() == null, "You can't use anonymous key handlers on KeyHandler with config!");
        String name = "_anonymous_" + _anonymousHandlerCount;
        addKeyHandler(name, "", keyID, global, handler);
        ++_anonymousHandlerCount;
    }

    public void addKeyHandler(String name, int defKeyID, KeyHandler handler) {
        addKeyHandler(name, "", defKeyID, false, handler);
    }

    public void addKeyHandler(String name, String keyDesc, int defKeyID, KeyHandler handler) {
        addKeyHandler(name, keyDesc, defKeyID, false, handler);
    }

    /**
     * Add a key handler.
     * @param keyDesc Description of the key in the configuration file
     * @param defKeyID Default key ID in config file
     * @param global If global=true, this key will have callback even if opening GUI.
     */
    public void addKeyHandler(String name, String keyDesc, int defKeyID, boolean global, KeyHandler handler) {
        if (_bindingMap.containsKey(name))
            throw new RuntimeException("Duplicate key: " + name + " of object " + handler);

        Configuration conf = getConfig();
        int keyID = defKeyID;
        if (conf != null) {
            keyID = conf.getInt(name, "keys", defKeyID, -1000, 1000, keyDesc);
        }
        KeyHandlerState kb = new KeyHandlerState(handler, keyID, global);
        _bindingMap.put(name, kb);
    }

    /**
     * Removes a key handler from map, if exists.
     */
    public void removeKeyHandler(String name) {
        KeyHandlerState kb = _bindingMap.get(name);
        if (kb != null)
            kb.dead = true;
    }

    public void resetBindingKey(String name, int newKey) {
        KeyHandlerState kb = _bindingMap.get(name);
        if (kb != null) {
            Configuration cfg = getConfig();
            if (cfg != null) {
                Property p = cfg.get("keys", name, kb.keyID, "");
                p.set(newKey);
            }

            kb.keyID = newKey;
            if (kb.keyDown)
                kb.handler.onKeyAbort();

            kb.keyDown = false;
        }
    }

    protected Configuration getConfig() {
        return null;
    }

    private void tick() {
        Iterator<Entry<String, KeyHandlerState>> iter = _bindingMap.entrySet().iterator();
        boolean shouldAbort = !ClientUtils.isPlayerInGame();

        while (iter.hasNext()) {
            Entry<String, KeyHandlerState> entry = iter.next();
            KeyHandlerState kb = entry.getValue();
            if (kb.dead) {
                iter.remove();
            } else {
                boolean down = getKeyDown(kb.keyID);

                if (kb.keyDown && shouldAbort) {
                    kb.keyDown = false;
                    kb.keyAborted = true;
                    kb.handler.onKeyAbort();
                } else if (!kb.keyDown && down && !shouldAbort && !kb.keyAborted) {
                    kb.keyDown = true;
                    kb.handler.onKeyDown();
                } else if (kb.keyDown && !down && !shouldAbort) {
                    kb.keyDown = false;
                    kb.handler.onKeyUp();
                } else if (kb.keyDown && down && !shouldAbort) {
                    kb.handler.onKeyTick();
                }

                if (!down) {
                    kb.keyAborted = false;
                }

                kb.keyDown = down;
            }
        }
    }

    private KeyHandlerState getKeyBinding(KeyHandler handler) {
        for (KeyHandlerState kb : _bindingMap.values()) {
            if (kb.handler == handler)
                return kb;
        }
        return null;
    }

    @SubscribeEvent
    public void _onEvent(ClientTickEvent event) {
        if (event.phase == Phase.START && active) {
            tick();
        }
    }

    private class KeyHandlerState {
        KeyHandler handler;
        boolean isGlobal;

        int keyID;
        boolean keyDown;
        boolean keyAborted;

        boolean dead;

        private KeyHandlerState(KeyHandler h, int k, boolean g) {
            handler = h;
            keyID = k;
            isGlobal = g;
        }
    }

}
