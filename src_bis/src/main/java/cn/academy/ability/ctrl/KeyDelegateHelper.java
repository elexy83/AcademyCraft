package cn.academy.ability.ctrl;

import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.KeyDelegate;
import cn.academy.datapart.CPData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Manages AcademyCraft key bindings and dispatches key events to KeyDelegates.
 *
 * Port notes:
 * - Original used LambdaLib2's key system + Forge KeyBindingEvent.
 * - Fabric uses KeyBindingHelper + ClientTickEvents.
 * - Slot keys are AC_KEY_0 through AC_KEY_4 (up to 5 preset slots).
 */
@Environment(EnvType.CLIENT)
public class KeyDelegateHelper {

    public static final int SLOT_COUNT = 5;

    private static final KeyBinding[] slotKeys = new KeyBinding[SLOT_COUNT];
    private static final boolean[] prevDown = new boolean[SLOT_COUNT];

    /** Key to toggle ability activation (like a toggle switch). */
    public static final KeyBinding KEY_ACTIVATE;

    static {
        KEY_ACTIVATE = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.academy.activate",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_Z,
                "key.category.academy"
        ));
    }

    public static void registerKeyBindings() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            final int slot = i;
            int defaultKey = GLFW.GLFW_KEY_1 + i; // Keys 1-5 by default
            slotKeys[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.academy.slot_" + i,
                    InputUtil.Type.KEYSYM,
                    defaultKey,
                    "key.category.academy"
            ));
        }

        // Tick handler: poll key state and dispatch to delegates
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            CPData cpData = null;
            // TODO: get cpData from attachment once ported
            // cpData = CPData.get(client.player);

            for (int i = 0; i < SLOT_COUNT; i++) {
                boolean down = slotKeys[i].isPressed();
                KeyDelegate delegate = ClientRuntime.instance().getDelegate(i);

                if (delegate != null) {
                    if (down && !prevDown[i]) {
                        delegate.onKeyDown();
                    } else if (down && prevDown[i]) {
                        delegate.onKeyTick();
                    } else if (!down && prevDown[i]) {
                        delegate.onKeyUp();
                    }
                }
                prevDown[i] = down;
            }

            // Handle activate toggle
            while (KEY_ACTIVATE.wasPressed()) {
                // TODO: toggle ability activation state
            }
        });
    }
}
