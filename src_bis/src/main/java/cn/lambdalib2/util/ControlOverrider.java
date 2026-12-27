package cn.lambdalib2.util;

import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.ClientDisconnectionFromServerEvent;
import cn.lambdalib2.event.forge.TickEvent;
import cn.lambdalib2.mixin.client.KeyBindingAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import java.util.*;

/**
 * Port of LambdaLib2 ControlOverrider (client only): temporarily disables the vanilla key bindings bound to
 * some keys (e.g. mouse buttons while ability mode is on).
 * <p>
 * The original removed the bindings from KeyBinding's key map by reflection. The port blocks the overridden keys
 * in KeyBinding#setKeyPressed / KeyBinding#onKeyPressed (see KeyBindingMixin) while no GUI is open, and resets
 * the pressed state of the bindings when an override starts.
 */
public class ControlOverrider {

    private static final Map<String, OverrideGroup> overrideGroups = new HashMap<>();
    private static final Set<Integer> activeKeys = new HashSet<>();
    private static boolean completeOverriding;
    private static Screen lastTickGui;
    private static boolean locksReleased = false;

    public static void init() {
        MinecraftForge.EVENT_BUS.register(Events.instance_);
    }

    /** Converts a GLFW input key to a LambdaLib2 key ID (mouse buttons are -100 + button). */
    public static int toKeyID(InputUtil.Key key) {
        if (key.getCategory() == InputUtil.Type.MOUSE) {
            return key.getCode() - 100;
        }
        return key.getCode();
    }

    /**
     * @return Whether vanilla handling of this key should be blocked now.
     */
    public static boolean isBlocked(InputUtil.Key key) {
        return isBlocked(toKeyID(key));
    }

    /** Same, for a LambdaLib2 key ID (see KeyManager): port addition, for the keys of the added content. */
    public static boolean isBlocked(int keyID) {
        if (locksReleased) {
            return false;
        }
        if (completeOverriding) {
            return true;
        }
        return activeKeys.contains(keyID);
    }

    /**
     * A complete override stops ALL minecraft keys to function. Currently you can open up complete override globally only once.
     */
    public static void startCompleteOverride() {
        if (!completeOverriding) {
            completeOverriding = true;
            for (KeyBinding kb : MinecraftClient.getInstance().options.allKeys) {
                unpress(kb);
            }
        }
    }

    public static void endCompleteOverride() {
        if (completeOverriding) {
            completeOverriding = false;
        } else {
            throw error("Try to stop complete override while not overriding at all");
        }
    }

    /**
     * Activates an override group. The previous group with given name is ended.
     */
    public static void override(String name, int... keys) {
        overrideGroups.put(name, new OverrideGroup(keys));
        rebuild();
    }

    /**
     * Ends an override group.
     */
    public static void endOverride(String name) {
        Optional.ofNullable(overrideGroups.get(name)).ifPresent(OverrideGroup::end);
    }

    private static void rebuild() {
        activeKeys.clear();

        Iterator<OverrideGroup> iter = overrideGroups.values().iterator();
        while (iter.hasNext()) {
            OverrideGroup group = iter.next();
            if (group.ended) {
                iter.remove();
            } else {
                for (int i : group.keys) {
                    activeKeys.add(i);
                }
            }
        }

        // pressedField.set(kb, false) for the overridden bindings
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options != null) {
            for (KeyBinding kb : mc.options.allKeys) {
                InputUtil.Key bound = ((KeyBindingAccessor) kb).ll2$getBoundKey();
                if (activeKeys.contains(toKeyID(bound))) {
                    unpress(kb);
                }
            }
        }
    }

    private static void unpress(KeyBinding kb) {
        kb.setPressed(false);
        ((KeyBindingAccessor) kb).ll2$setTimesPressed(0);
    }

    private static RuntimeException error(String s) {
        return new RuntimeException("ControlOverrider error: " + s);
    }

    public enum Events {
        instance_;

        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent cte) {
            Screen cgs = MinecraftClient.getInstance().currentScreen;
            if (lastTickGui == null && cgs != null) {
                // releaseLocks
                locksReleased = true;
            }
            if (lastTickGui != null && cgs == null) {
                // restoreLocks
                locksReleased = false;
                rebuild();
            }
            lastTickGui = cgs;
        }

        @SubscribeEvent
        public void onDisconnect(ClientDisconnectionFromServerEvent evt) {
            activeKeys.clear();
            completeOverriding = false;
            overrideGroups.clear();
        }
    }

    /**
     * A group of key overrides with lifetime.
     */
    private static final class OverrideGroup {
        private final int[] keys;
        private boolean ended = false;

        public OverrideGroup(int... _keys) {
            keys = _keys;
        }

        public void end() {
            ended = true;
            ControlOverrider.rebuild();
        }
    }
}
