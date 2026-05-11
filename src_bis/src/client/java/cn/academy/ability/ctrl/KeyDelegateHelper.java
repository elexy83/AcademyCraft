package cn.academy.ability.ctrl;

import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.KeyDelegate;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.PresetData;
import cn.academy.network.NetworkManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Manages AcademyCraft key bindings and dispatches key events to KeyDelegates.
 * Literal port of key behavior.
 */
@Environment(EnvType.CLIENT)
public class KeyDelegateHelper {

    public static final int SLOT_COUNT = 4;

    private static final KeyBinding[] slotKeys = new KeyBinding[SLOT_COUNT];
    private static final boolean[] prevDown = new boolean[SLOT_COUNT];

    public static final KeyBinding KEY_ACTIVATE;
    public static final KeyBinding KEY_OPEN_TERMINAL;
    public static final KeyBinding KEY_SKILL_TREE;
    public static final KeyBinding KEY_SWITCH_PRESET;
    public static final KeyBinding KEY_EDIT_PRESET;

    static {
        KEY_ACTIVATE = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.academy.activate", GLFW.GLFW_KEY_V, "key.category.academy"));

        KEY_OPEN_TERMINAL = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.academy.open_terminal", GLFW.GLFW_KEY_LEFT_ALT, "key.category.academy"));

        KEY_SKILL_TREE = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.academy.skill_tree", GLFW.GLFW_KEY_Y, "key.category.academy"));

        KEY_SWITCH_PRESET = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.academy.switch_preset", GLFW.GLFW_KEY_C, "key.category.academy"));

        KEY_EDIT_PRESET = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.academy.edit_preset", GLFW.GLFW_KEY_N, "key.category.academy"));
    }

    public static void registerKeyBindings() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            int defaultKey = switch (i) {
                case 0 -> GLFW.GLFW_KEY_R;
                case 1 -> GLFW.GLFW_KEY_F;
                default -> GLFW.GLFW_KEY_G + (i - 2);
            };
            slotKeys[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.academy.slot_" + i, defaultKey, "key.category.academy"));
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            AbilityData aData = AbilityData.get(client.player);
            CPData cpData = CPData.get(client.player);

            if (!aData.hasCategory()) return;

            // V: Ability toggle
            while (KEY_ACTIVATE.wasPressed()) {
                boolean newState = !cpData.isActivated();
                ClientPlayNetworking.send(new NetworkManager.AbilityActivatePayload(newState));
                cpData.setActivateState(client.player, newState);
                client.player.sendMessage(Text.literal("Ability Mode: " + (newState ? "ON" : "OFF")), true);
            }

            // C: Switch Preset
            while (KEY_SWITCH_PRESET.wasPressed()) {
                PresetData pData = PresetData.get(client.player);
                int next = (pData.getActivePreset() + 1) % PresetData.PRESET_COUNT;
                ClientPlayNetworking.send(new NetworkManager.PresetSwitchPayload(next));
                client.player.sendMessage(Text.literal("Switched to Preset " + (next + 1)), true);
            }

            // N: Edit Preset
            while (KEY_EDIT_PRESET.wasPressed()) {
                ClientPlayNetworking.send(new NetworkManager.OpenPresetEditPayload());
            }

            if (cpData.isActivated()) {
                for (int i = 0; i < SLOT_COUNT; i++) {
                    boolean down = slotKeys[i].isPressed();
                    KeyDelegate delegate = ClientRuntime.instance().getDelegate(i);
                    if (delegate != null) {
                        if (down && !prevDown[i]) delegate.onKeyDown();
                        else if (down && prevDown[i]) delegate.onKeyTick();
                        else if (!down && prevDown[i]) delegate.onKeyUp();
                    }
                    prevDown[i] = down;
                }
            }
        });
    }
}
