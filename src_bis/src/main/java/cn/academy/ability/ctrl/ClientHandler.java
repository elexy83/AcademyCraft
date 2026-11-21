package cn.academy.ability.ctrl;

import cn.academy.AcademyCraft;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.client.auxgui.CPBar;
import cn.academy.client.auxgui.PresetEditUI;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.PresetData;
import cn.academy.event.ConfigModifyEvent;
import cn.academy.event.ability.FlushControlEvent;
import cn.academy.event.ability.PresetSwitchEvent;
import cn.academy.util.RegACKeyHandler;
import cn.lambdalib2.config.Configuration;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.input.KeyHandler;
import cn.lambdalib2.input.KeyManager;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.lwjgl.glfw.GLFW;

/**
 * Misc key event listener for skill events. (client only)
 */
public final class ClientHandler {

    // Name constants for looking up keys in ACKeyHandler.
    public static final String
        KEY_SWITCH_PRESET = "switch_preset",
        KEY_EDIT_PRESET = "edit_preset",
        KEY_ACTIVATE_ABILITY = "ability_activation";

    // Keyboard.KEY_R / KEY_F (LWJGL2) -> GLFW codes
    private static final int[] keyIDsInit = new int[] {
            KeyManager.MOUSE_LEFT,
            KeyManager.MOUSE_RIGHT,
            GLFW.GLFW_KEY_R,
            GLFW.GLFW_KEY_F
    };

    private static final int[] keyIDs = new int[keyIDsInit.length];

    /** FMLInitializationEvent callback of the original. */
    public static void init() {
        updateAbilityKeys();
        for (int i = 0; i < keyIDsInit.length; ++i) {
            cn.academy.terminal.app.settings.SettingsUI.addProperty(cn.academy.terminal.app.settings.PropertyElements.KEY,
                    "keys", "ability_" + i, keyIDsInit[i], false);
        }
        MinecraftForge.EVENT_BUS.register(ConfigHandler.instance);
    }

    private static void updateAbilityKeys() {
        Configuration cfg = AcademyCraft.config;
        for (int i = 0; i < getKeyCount(); ++i) {
            keyIDs[i] = cfg.getInt("ability_" + i, "keys",
                    keyIDsInit[i], -1000, 1000, "Ability control key #" + i);
        }

        MinecraftForge.EVENT_BUS.post(new FlushControlEvent());
    }

    public static int getKeyMapping(int id) {
        return keyIDs[id];
    }

    public static int getKeyCount() {
        return keyIDsInit.length;
    }

    /**
     * The key to activate and deactivate the ability, might have other uses in certain circumstances,
     *  e.g. quit charging when using ability.
     */
    @RegACKeyHandler(name = KEY_ACTIVATE_ABILITY, keyID = GLFW.GLFW_KEY_V)
    public static KeyHandler keyActivate = new KeyHandler() {

        double lastKeyDown;

        @Override
        public void onKeyUp() {
            double delta = GameTimer.getTime() - lastKeyDown;
            if (delta < 0.300) {
                PlayerEntity player = getPlayer();
                AbilityData aData = AbilityData.get(player);

                if (aData.hasCategory()) {
                    ClientRuntime.instance().getActivateHandler().onKeyDown(player);
                }
            }

            CPBar.instance.stopDisplayNumbers();
        }

        @Override
        public void onKeyDown() {
            lastKeyDown = GameTimer.getTime();
            CPBar.instance.startDisplayNumbers();
        }

    };

    @RegACKeyHandler(name = KEY_EDIT_PRESET, keyID = GLFW.GLFW_KEY_N)
    public static KeyHandler keyEditPreset = new KeyHandler() {
        @Override
        public void onKeyDown() {
            if (AbilityData.get(getPlayer()).hasCategory()) {
                MinecraftClient.getInstance().setScreen(new PresetEditUI());
            }
        }
    };

    @RegACKeyHandler(name = KEY_SWITCH_PRESET, keyID = GLFW.GLFW_KEY_C)
    public static KeyHandler keySwitchPreset = new KeyHandler() {
        @Override
        public void onKeyDown() {
            PresetData data = PresetData.get(getPlayer());
            CPData cpData = CPData.get(getPlayer());

            if (cpData.isActivated()) {
                int next = (data.getCurrentID() + 1) % PresetData.MAX_PRESETS;
                data.switchFromClient(next);
                MinecraftForge.EVENT_BUS.post(new PresetSwitchEvent(data.getEntity()));
            }
        }
    };

    public enum ConfigHandler {
        instance;

        @SubscribeEvent
        public void onConfigModify(ConfigModifyEvent evt) {
            updateAbilityKeys();
        }
    }

}
