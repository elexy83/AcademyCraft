package cn.academy;

import cn.academy.ability.CategoryManager;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.block.block.*;
import cn.academy.datapart.AbilityData;
import cn.academy.ACScreenHandlers;
import cn.academy.entity.ACEntities;
import cn.academy.datapart.ACDataAttachments;
import cn.academy.energy.impl.WirelessSystem;
import cn.academy.network.NetworkManager;
import cn.academy.worldgen.ACWorldGen;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * AcademyCraft - Fabric 1.21.1 port.
 *
 * Port notes (see PORTING_NOTES.md for full context):
 * - LambdaLib2 removed entirely; replaced with Fabric API.
 * - Scala code converted to Java.
 * - @RegistryMod/@StateEventCallback replaced with ModInitializer + manual registration.
 * - SimpleNetworkWrapper replaced with Fabric Networking (CustomPayload).
 * - Forge capability system replaced with Fabric AttachmentType.
 * - Forge event bus replaced with Fabric event callbacks.
 * - CreativeTabs replaced with FabricItemGroup.
 *
 * Original authors: acaly, WeathFolD, KS (Lambda Innovation)
 */
public class AcademyCraft implements ModInitializer {

    public static final String MOD_ID = "academy";
    public static final String VERSION = "1.1.3-fabric";
    public static final boolean DEBUG_MODE = false;
    public static final Logger LOGGER = LoggerFactory.getLogger("AcademyCraft");

    /** Creative tab RegistryKey - instance created in ACItems */
    public static final RegistryKey<ItemGroup> CREATIVE_TAB_KEY =
            RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(MOD_ID, "academycraft"));

    public static AcademyCraft INSTANCE;

    @Override
    public void onInitialize() {
        INSTANCE = this;
        LOGGER.info("Starting AcademyCraft {}", VERSION);
        LOGGER.info("Copyright (c) Lambda Innovation, 2013-2018");
        LOGGER.info("Fabric 1.21.1 port - https://ac.li-dev.cn/");

        // Registration order matters:
        // 1. Data attachments (player data types)
        ACDataAttachments.register();

        // 2. Blocks and items
        ACBlocks.register();
        ACItems.register();

        // 3. Block entity types
        ACBlockEntities.register();

        // 3c. Screen handler types
        ACScreenHandlers.register();

        // 3b. Entity types
        ACEntities.register();

        // 4. Network packets
        NetworkManager.registerServerReceivers();

        // 4.5. Terminal Apps
        cn.academy.terminal.AppRegistry.register(cn.academy.terminal.app.SkillTreeApp.INSTANCE);
        cn.academy.terminal.AppRegistry.register(cn.academy.terminal.app.FreqTransmitterApp.INSTANCE);
        cn.academy.terminal.AppRegistry.register(cn.academy.terminal.app.MediaPlayerApp.INSTANCE);

        // 5. Ability categories
        VanillaCategories.register();
        CategoryManager.INSTANCE.finalizeRegistration();

        // 6. Energy system events
        WirelessSystem.register();

        // 7. World generation
        ACWorldGen.register();

        // 8. Server events (energy tick, etc.)
        ServerTickEvents.END_SERVER_TICK.register(WirelessSystem.INSTANCE::onServerTick);

        // 9. Sync AbilityData to client on join
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register(
            (handler, sender, server) ->
                NetworkManager.sendAbilityDataSync(handler.player, AbilityData.get(handler.player)));

        // Register Commands
        cn.academy.command.ACCommand.register();

        LOGGER.info("AcademyCraft initialization complete.");
    }

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }
}
