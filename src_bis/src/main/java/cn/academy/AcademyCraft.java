package cn.academy;

import cn.academy.ability.AbilityPipeline;
import cn.academy.ability.CategoryManager;
import cn.academy.ability.Controllable;
import cn.academy.ability.context.ContextManager;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import cn.academy.datapart.PresetData;
import cn.lambdalib2.LambdaLib2;
import cn.lambdalib2.config.Configuration;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.util.SideUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Academy Craft Mod Main Class
 * <p>
 * Port: the Forge lifecycle (preInit / init / postInit with LambdaLib2's @StateEventCallback / @RegistryCallback)
 * is replayed in {@link #onInitialize()} in the same order, with explicit calls instead of annotation scanning.
 *
 * @author acaly, WeathFolD, KS
 */
public class AcademyCraft implements ModInitializer {

    public static final String MODID = "academy";

    public static final String VERSION = FabricLoader.getInstance().getModContainer(MODID)
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("@VERSION@");

    /** Original: VERSION.startsWith("@") - i.e. true in development builds. */
    public static final boolean DEBUG_MODE = FabricLoader.getInstance().isDevelopmentEnvironment();

    public static final Logger log = LogManager.getLogger("AcademyCraft");

    public static Configuration config;

    public static Identifier id(String path) {
        return Identifier.of(MODID, path);
    }

    @Override
    public void onInitialize() {
        LambdaLib2.init();

        // ---- preInit ----
        log.info("Starting AcademyCraft");
        log.info("Copyright (c) Lambda Innovation, 2013-2018");
        log.info("https://ac.li-dev.cn/");

        config = new Configuration(FabricLoader.getInstance().getConfigDir().resolve("academy.cfg"));
        // The original's analytic system (usage statistics sent to Lambda Innovation) is not ported.

        // RegistryCallback: blocks and items
        cn.academy.block.block.ACFluids.register();
        ACBlocks.register();
        ACItems.register();
        cn.academy.block.ACTileEntities.register();
        // Mental Out: Exterior, the brain vat (not part of the original mod)
        cn.academy.ability.vanilla.mentalout.vat.MentalOutContent.register();
        // Dark Matter: the matter fabricator and the white beetle (not part of the original mod)
        cn.academy.ability.vanilla.darkmatter.machine.DarkMatterContent.register();
        // Liquid Shadow: the capsules of liquid metal, the shaped weapons and armor, the clones (not part of the
        // original mod)
        cn.academy.ability.vanilla.liquidshadow.item.LiquidItems.register();
        // The security robots of Academy City (not part of the original mod)
        cn.academy.robot.SecurityRobotContent.register();
        // Enemies of Academy City: the HsPS-15 powered suits (not part of the original mod)
        cn.academy.enemy.EnemyContent.register();
        // Baba Yoshio: his Great Danes, his Mantis, his hideouts (not part of the original mod)
        cn.academy.enemy.baba.BabaContent.register();
        // Sogiita Gunha: his rare appearances, his colored explosions (not part of the original mod)
        cn.academy.enemy.sogiita.SogiitaContent.register();
        // Kuroyoru Umidori: her rare appearances, her nitrogen lances (not part of the original mod)
        cn.academy.enemy.kuroyoru.KuroyoruContent.register();
        // The cyborg parts and the Cyborg Therapy Unit that installs them (not part of the original mod)
        cn.academy.cyborg.CyborgContent.register();
        // Rogue espers: delinquent espers in gangs, at night (not part of the original mod)
        cn.academy.enemy.esper.RogueEsperContent.register();
        // The Precision Assembly Unit, its components, the plans (not part of the original mod)
        cn.academy.assembly.AssemblyContent.register();
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(
                cn.academy.entity.ACEntities.LIQUID_CLONE,
                cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone.createAttributes());
        // IC2Support on Team Reborn Energy: the energy bridges exist when the API is loaded (IC2 in the original)
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("team_reborn_energy")) {
            cn.academy.support.ic2.IC2Support.register();
        }
        cn.academy.crafting.OversizedShapedRecipeSerializer.register();
        // @StateEventCallback preInit
        cn.academy.item.ACItemAdditionalRegistry.preInit();
        // ElectronBomb.EffectDelegate (@StateEventCallback preInit)
        cn.academy.ability.vanilla.meltdowner.skill.ElectronBomb.EffectDelegate.preInit();
        // Apps: MediaAppInit, then RegAppImpl (by priority; same priority: the original scan order)
        cn.academy.misc.media.MediaApp.init();
        cn.academy.terminal.RegApp.Impl.register(cn.academy.terminal.app.AppFreqTransmitter.class,
                cn.academy.terminal.app.AppSkillTree.class, cn.academy.terminal.app.AppTutorial.class,
                cn.academy.terminal.app.settings.AppSettings.class,
                cn.academy.terminal.app.AppAbout.class);
        // RegEntity
        cn.academy.entity.ACEntities.register();
        cn.academy.enemy.EnemyContent.registerSpawns();
        cn.academy.enemy.baba.BabaContent.registerSpawns();
        cn.academy.enemy.sogiita.SogiitaContent.registerEvents();
        cn.academy.enemy.kuroyoru.KuroyoruContent.registerEvents();
        cn.academy.cyborg.CyborgContent.registerEvents();
        cn.academy.enemy.esper.RogueEsperContent.registerSpawns();

        // DataParts (RegDataPartImpl)
        RegDataPart.Impl.register(AbilityData.class, CPData.class, CooldownData.class, PresetData.class,
                cn.academy.ability.develop.DevelopData.class, cn.academy.ability.develop.PortableDevData.class,
                cn.academy.terminal.TerminalData.class, cn.academy.tutorial.TutorialData.class,
                cn.academy.misc.media.MediaAcquireData.class,
                cn.academy.ability.vanilla.teleporter.skill.LocTeleportData.class,
                cn.academy.ability.vanilla.mentalout.MentalOutData.class,
                cn.academy.ability.vanilla.hydrohand.HydroData.class,
                cn.academy.ability.vanilla.darkmatter.DarkMatterData.class,
                cn.academy.ability.vanilla.liquidshadow.LiquidShadowData.class,
                cn.academy.cyborg.CyborgData.class,
                cn.academy.assembly.AssemblyData.class);
        if (SideUtils.isClientEnvironment()) {
            AcademyCraftClient.registerClientDataParts();
        }
        EntityData.bake();

        // ---- init ----
        Controllable.init();
        ContextManager.init();
        ACConfig.__onInit();
        AbilityPipeline._init();
        // @RegEventHandler
        cn.lambdalib2.event.MinecraftForge.EVENT_BUS.register(CPData.Events.instance);
        cn.lambdalib2.event.MinecraftForge.EVENT_BUS.register(CooldownData._Events.instance);
        cn.lambdalib2.event.MinecraftForge.EVENT_BUS.register(PresetData.Events.instance);
        CooldownData._init();
        PresetData.init();
        cn.academy.entity.EntityCoinThrowing.EventListener.init();
        cn.academy.ability.RegCategory.Impl.register(cn.academy.ability.vanilla.VanillaCategories.class);
        cn.academy.ability.vanilla.VanillaCategories.init();
        cn.academy.ability.vanilla.electromaster.CatElectromaster.init();
        // Meltdowner (@StateEventCallback: SBNetDelegate, MDDamageHelper)
        cn.academy.ability.vanilla.meltdowner.skill.SBNetDelegate.init();
        cn.academy.ability.vanilla.meltdowner.skill.MDDamageHelper.init();
        // Teleporter (LTNetDelegate @StateEventCallback)
        cn.academy.ability.vanilla.teleporter.skill.LTNetDelegate._init();
        // Mental Out (not part of the original mod)
        cn.academy.ability.vanilla.mentalout.ai.MindControl.init();
        cn.academy.ability.vanilla.mentalout.skill.BerserkMode.init();
        cn.academy.ability.vanilla.mentalout.MOSounds.register();
        // Liquid Shadow's own sounds (not part of the original mod)
        cn.academy.ability.vanilla.liquidshadow.LSSounds.register();
        cn.academy.advancements.ACAdvancements.init();
        cn.academy.energy.api.IFNodeManager.init();
        cn.academy.energy.api.IFReceiverManager.init();
        cn.academy.support.EnergyItemHelper.init();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("team_reborn_energy")) {
            cn.academy.support.ic2.IC2Support.init();
        }
        cn.academy.util.DebugHelper.init();
        cn.academy.worldgen.WorldGenInit.init();
        // Energy: @RegEventHandler WirelessSystem, network delegates of the machine GUIs (@StateEventCallback)
        cn.lambdalib2.event.MinecraftForge.EVENT_BUS.register(cn.academy.energy.impl.WirelessSystem.INSTANCE);
        cn.academy.core.client.ui.WirelessNetDelegate.init();
        cn.academy.energy.client.ui.NodeNetworkProxy.init();
        cn.academy.energy.client.ui.MatrixNetProxy.init();
        cn.academy.crafting.client.ui.MFNetDelegate.init();
        cn.academy.ability.client.ui.SkillTreeNetDelegate.init();
        // Crafting (MFIFRecipes @StateEventCallback); the ore dictionary recipes need the server's tags
        cn.academy.crafting.MetalFormerRecipes._init();
        cn.academy.crafting.MFIFRecipes.init();
        cn.academy.ability.vanilla.liquidshadow.item.LiquidItems.addRecipes();
        ServerLifecycleEvents.SERVER_STARTED.register(server -> cn.academy.crafting.MFIFRecipes.initOreDictRecipes(
                server.getRecipeManager(), server.getOverworld()));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                cn.academy.crafting.MFIFRecipes.initOreDictRecipes(server.getRecipeManager(), server.getOverworld());
            }
        });
        // Tutorial (@StateEventCallback)
        cn.academy.tutorial.Conditions._init();
        cn.academy.tutorial.TutorialData.__init();
        // Media (MediaManagerInit @StateEventCallback)
        cn.academy.misc.media.MediaManagerInit.init();
        // @RegGuiHandler
        cn.lambdalib2.registry.mc.gui.RegGuiHandler.Impl.register(MODID,
                cn.academy.block.block.BlockNode.class,
                cn.academy.block.block.BlockMatrix.class,
                cn.academy.block.block.BlockSolarGen.class,
                cn.academy.block.block.BlockWindGenBase.class,
                cn.academy.block.block.BlockWindGenMain.class,
                cn.academy.block.block.BlockPhaseGen.class,
                cn.academy.block.block.BlockMetalFormer.class,
                cn.academy.block.block.BlockImagFusor.class,
                cn.academy.block.block.BlockAbilityInterferer.class,
                cn.academy.ability.vanilla.mentalout.vat.BlockExteriorVat.class,
                cn.academy.ability.vanilla.darkmatter.machine.BlockMatterFabricator.class,
                cn.academy.cyborg.unit.BlockTherapyUnit.class,
                cn.academy.assembly.unit.BlockAssemblyUnit.class);

        // ---- postInit ----
        CategoryManager.postInit();
        // TutorialInit.initConditions (@StateEventCallback postInit: needs the apps and their items)
        cn.academy.tutorial.TutorialInit.initConditions();

        // FMLServerStartingEvent#registerServerCommand (@RegCommand)
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            cn.academy.command.CommandAIMBase.serverInit(dispatcher);
            cn.academy.command.CommandACACH.serverInit(dispatcher);
        });

        ServerLifecycleEvents.SERVER_STARTING.register(server -> ACConfig.updateConfig(null));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> config.save());

        config.save();
    }

    /**
     * Simply a fast route to print debug message.
     */
    public static void debug(Object msg) {
        if (DEBUG_MODE) {
            log.info(msg);
        }
    }

}
