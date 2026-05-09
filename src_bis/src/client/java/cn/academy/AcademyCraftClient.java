package cn.academy;

import cn.academy.ability.ctrl.KeyDelegateHelper;
import cn.academy.network.NetworkManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Client-side initializer for AcademyCraft Fabric port.
 *
 * Port notes:
 * - @SideOnly(Side.CLIENT) code moved here or to classes in src/client/java.
 * - ModelLoader.setCustomModelResourceLocation calls replaced with
 *   standard Fabric model registration (models/item/*.json as usual).
 * - Client render registration happens here.
 * - Key bindings registered here.
 */
@Environment(EnvType.CLIENT)
public class AcademyCraftClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Register client-side network packet receivers
        NetworkManager.registerClientReceivers();

        // Register key bindings for ability activation
        KeyDelegateHelper.registerKeyBindings();

        // TODO: Register block entity renderers
        // ACBlockEntityRenderers.register();

        // TODO: Register particle factories
        // ACParticles.registerFactories();

        // TODO: Register item property overrides (for multi-model items like InductionFactor)
        // ACItemPropertyOverrides.register();

        AcademyCraft.LOGGER.info("AcademyCraft client initialization complete.");
    }
}
