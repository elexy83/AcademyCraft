package cn.academy;

import cn.academy.ACScreenHandlers;
import cn.academy.ability.ctrl.KeyDelegateHelper;
import cn.academy.network.NetworkManager;
import cn.academy.ability.develop.DeveloperType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.HandledScreens;

/**
 * Client-side initializer for AcademyCraft Fabric port.
 */
@Environment(EnvType.CLIENT)
public class AcademyCraftClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Register client-side network packet receivers
        cn.academy.network.ClientNetworkHelper.registerClientReceivers();

        // Register key bindings for ability activation
        KeyDelegateHelper.registerKeyBindings();

        // Register HUD
        cn.academy.client.ACHud.register();

        // Register screens for machine GUIs
        HandledScreens.register(ACScreenHandlers.METAL_FORMER, cn.academy.screen.MetalFormerScreen::new);
        HandledScreens.register(ACScreenHandlers.IMAG_FUSOR,   cn.academy.screen.ImagFusorScreen::new);
        HandledScreens.register(ACScreenHandlers.NODE,         cn.academy.screen.NodeScreen::new);
        HandledScreens.register(ACScreenHandlers.MATRIX,       cn.academy.screen.MatrixScreen::new);
        HandledScreens.register(ACScreenHandlers.SOLAR_GEN,    cn.academy.screen.SolarGenScreen::new);
        HandledScreens.register(ACScreenHandlers.DEVELOPER,    cn.academy.screen.DeveloperScreen::new);
        HandledScreens.register(ACScreenHandlers.PRESET_EDIT,  cn.academy.screen.PresetEditScreen::new);

        AcademyCraft.LOGGER.info("AcademyCraft client initialization complete.");
    }
}
