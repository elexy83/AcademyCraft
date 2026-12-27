package cn.academy;

import cn.academy.client.render.entity.RenderEntityBlock;
import cn.academy.client.render.entity.RendererCoinThrowing;
import cn.academy.client.render.entity.RippleMarkRender;
import cn.academy.entity.ACEntities;
import cn.academy.entity.EntityArc;
import cn.academy.entity.EntityRailgunFX;
import cn.academy.entity.EntitySurroundArc;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.ctrl.ClientHandler;
import cn.academy.util.RegACKeyHandler;
import cn.lambdalib2.LambdaLib2Client;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.ClientDisconnectionFromServerEvent;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import cn.academy.client.ClientResources;
import cn.academy.client.auxgui.ACHud;
import cn.academy.client.auxgui.BackgroundMask;
import cn.academy.client.auxgui.CPBar;
import cn.academy.client.auxgui.KeyHintUI;
import cn.academy.client.auxgui.PresetEditUI;
import cn.lambdalib2.registry.mc.gui.RegAuxGui;

/**
 * Client initializer: replays the client-side (@SideOnly(CLIENT)) registrations of the original.
 */
public class AcademyCraftClient implements ClientModInitializer {

    /** Client-only DataParts must be registered before EntityData is baked (called from AcademyCraft). */
    static void registerClientDataParts() {
        RegDataPart.Impl.register(ClientRuntime.class, cn.lambdalib2.renderhook.DummyRenderData.class,
                cn.academy.misc.media.MediaBackend.class, cn.academy.datapart.HandRenderOverrideData.class);
    }

    @Override
    public void onInitializeClient() {
        LambdaLib2Client.init();

        MinecraftForge.EVENT_BUS.register(ClientRuntime.Events.instance);

        ClientHandler.init();
        RegACKeyHandler.Impl.register(ClientHandler.class, cn.academy.client.auxgui.TerminalUI.class);

        MinecraftForge.EVENT_BUS.register(this);

        registerEntityRenderers();
        registerClientContexts();
        cn.lambdalib2.registry.mc.gui.RegGuiHandler.Impl.registerScreens();
        cn.academy.client.render.item.ItemModelPredicates.register();
        registerBlockEntityRenderers();
        registerFluidRenders();
        cn.academy.ability.client.ui.SkillPosEditorUI.init();
        // EntitySilbarn.init (@StateEventCallback, client): the fragments of a broken silbarn
        cn.academy.entity.EntitySilbarn.init();
        // Teleporter: TPParticleFactory (@StateEventCallback postInit, client), CriticalHitEffect (@RegEventHandler)
        cn.academy.client.render.misc.TPParticleFactory.postInit();
        cn.academy.ability.vanilla.teleporter.client.CriticalHitEffect.init();
        // BlockDeveloper.EventHandler: no block highlight on the developers
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, hitResult) ->
                !(hitResult instanceof net.minecraft.util.hit.BlockHitResult bhr
                        && hitResult.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK
                        && context.world().getBlockState(bhr.getBlockPos()).getBlock()
                                instanceof cn.academy.block.block.BlockDeveloper));
        // Ore dictionary recipes of the Metal Former on a client connected to a remote server (slot checks)
        net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
            if (client && !net.minecraft.client.MinecraftClient.getInstance().isIntegratedServerRunning()) {
                cn.academy.crafting.MFIFRecipes.initOreDictRecipes(null, null);
            }
        });

        // Everything that needs a GL context runs once the client has started
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> onClientStarted());
    }

    /**
     * @RegEntityRender of the original. 1.12 looked renderers up along the class hierarchy, so subclasses without their
     * own renderer (EntityIntensifyEffect, MagManipEntityBlock) use their superclass' one.
     */
    private static void registerEntityRenderers() {
        EntityRendererRegistry.register(ACEntities.ENTITY_BLOCK, RenderEntityBlock::new);
        EntityRendererRegistry.register(ACEntities.MAG_MANIP_ENTITY_BLOCK, RenderEntityBlock::new);
        EntityRendererRegistry.register(ACEntities.COIN_THROWING, RendererCoinThrowing::new);
        EntityRendererRegistry.register(ACEntities.MAG_HOOK, cn.academy.client.render.entity.RendererMagHook::new);
        EntityRendererRegistry.register(ACEntities.SILBARN, cn.academy.entity.EntitySilbarn.RenderSibarn::new);
        // Meltdowner
        EntityRendererRegistry.register(ACEntities.MD_BALL, cn.academy.entity.EntityMdBall.R::new);
        EntityRendererRegistry.register(ACEntities.MD_RAY_SMALL, cn.academy.entity.EntityMdRaySmall.SmallMdRayRender::new);
        EntityRendererRegistry.register(ACEntities.MD_RAY, cn.academy.entity.EntityMDRay.MDRayRender::new);
        EntityRendererRegistry.register(ACEntities.BARRAGE_RAY_PRE, cn.academy.entity.EntityBarrageRayPre.BRPRender::new);
        EntityRendererRegistry.register(ACEntities.MD_RAY_BARRAGE, cn.academy.entity.EntityMdRayBarrage.BarrageRenderer::new);
        EntityRendererRegistry.register(ACEntities.MINE_RAY_BASIC, cn.academy.entity.EntityMineRayBasic.BasicMineRayRender::new);
        EntityRendererRegistry.register(ACEntities.MINE_RAY_EXPERT, cn.academy.entity.EntityMineRayExpert.ExpertRayRenderer::new);
        EntityRendererRegistry.register(ACEntities.MINE_RAY_LUCK, cn.academy.entity.EntityMineRayLuck.LuckRayRender::new);
        EntityRendererRegistry.register(ACEntities.MD_SHIELD, cn.academy.client.render.entity.RenderMdShield::new);
        EntityRendererRegistry.register(ACEntities.DIAMOND_SHIELD, cn.academy.client.render.entity.RenderDiamondShield::new);
        // Teleporter
        EntityRendererRegistry.register(ACEntities.TP_MARKING, cn.academy.client.render.entity.MarkRender::new);
        EntityRendererRegistry.register(ACEntities.MARKER, cn.academy.client.render.entity.RenderMarker::new);
        EntityRendererRegistry.register(ACEntities.BLOOD_SPLASH, cn.academy.entity.EntityBloodSplash.SplashRenderer::new);
        // Vector manipulation (and the generic effects)
        EntityRendererRegistry.register(ACEntities.BLOOD_SPRAY,
                cn.academy.ability.vanilla.generic.client.effect.BloodSprayEffect.BloodSprayRenderer::new);
        EntityRendererRegistry.register(ACEntities.SMOKE_EFFECT,
                cn.academy.ability.vanilla.generic.client.effect.SmokeEffect.SmokeEffectRenderer::new);
        EntityRendererRegistry.register(ACEntities.PARABOLA_EFFECT,
                cn.academy.ability.vanilla.vecmanip.client.effect.ParabolaEffect.ParabolaRenderer::new);
        EntityRendererRegistry.register(ACEntities.WAVE_EFFECT,
                cn.academy.ability.vanilla.vecmanip.client.effect.WaveEffect.WaveEffectRenderer::new);
        EntityRendererRegistry.register(ACEntities.STORM_WING_EFFECT,
                cn.academy.ability.vanilla.vecmanip.client.effect.StormWingEffect.StormWingEffectRender::new);
        EntityRendererRegistry.register(ACEntities.PLASMA_TORNADO,
                cn.academy.ability.vanilla.vecmanip.skill.Tornado.TornadoEntityRenderer::new);
        EntityRendererRegistry.register(ACEntities.PLASMA_BODY_EFFECT,
                cn.academy.ability.vanilla.vecmanip.client.effect.PlasmaBodyEffect.PlasmaBodyRenderer::new);
        EntityRendererRegistry.register(ACEntities.ARC, EntityArc.Renderer::new);
        EntityRendererRegistry.register(ACEntities.SURROUND_ARC, EntitySurroundArc.Renderer::new);
        EntityRendererRegistry.register(ACEntities.INTENSIFY_EFFECT, EntitySurroundArc.Renderer::new);
        EntityRendererRegistry.register(ACEntities.RAILGUN_FX, EntityRailgunFX.RailgunRender::new);
        EntityRendererRegistry.register(ACEntities.RIPPLE_MARK, RippleMarkRender::new);
        // Mental Out (not part of the original mod)
        EntityRendererRegistry.register(ACEntities.MIND_RING,
                cn.academy.ability.vanilla.mentalout.client.MindRingRender::new);
        EntityRendererRegistry.register(ACEntities.MIND_FIELD,
                cn.academy.ability.vanilla.mentalout.client.MindFieldRender::new);
        net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry.INSTANCE.register(ACItems.remote_control,
                new cn.academy.ability.vanilla.mentalout.client.RemoteControlItemRender());
        // its signs (POWER_DESIGN.md § 11): the star in the eyes, the frozen pose, Exterior's negative
        cn.academy.ability.vanilla.mentalout.client.MOClient.init();
        // Hydro Hand (not part of the original mod): renderers, the serpents of the players around, HUD
        cn.academy.ability.vanilla.hydrohand.client.HydroClient.init();
        // Dark Matter (not part of the original mod): renderers, the wings of the players around, double jump
        cn.academy.ability.vanilla.darkmatter.client.DMClient.init();
        // Liquid Shadow (not part of the original mod): renderers, the shapes held by the players around, HUD
        cn.academy.ability.vanilla.liquidshadow.client.LSClient.init();
        // Security robots (not part of the original mod)
        cn.academy.robot.client.RobotClient.init();
        // Enemies (not part of the original mod)
        cn.academy.enemy.client.EnemyClient.init();
        cn.academy.enemy.baba.client.BabaClient.init();
        cn.academy.enemy.sogiita.client.SogiitaClient.init();
        cn.academy.enemy.kuroyoru.client.KuroyoruClient.init();
        cn.academy.enemy.esper.client.RogueEsperClient.init();
        // The cyborg parts and the Cyborg Therapy Unit (not part of the original mod)
        cn.academy.cyborg.client.CyborgClient.init();
        // The Precision Assembly Unit (not part of the original mod)
        cn.academy.assembly.client.AssemblyClient.init();
        EntityRendererRegistry.register(ACEntities.MINE_DETECT_HANDLER,
                cn.academy.ability.vanilla.electromaster.skill.HandlerRender::new);
    }

    /** @RegTileEntityRender of the original. */
    private static void registerBlockEntityRenderers() {
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.MATRIX, ctx -> cn.academy.client.render.block.RenderMatrix.instance);
        // Mental Out (not part of the original mod; RenderExteriorVatV1: the vat drawn by code)
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.ability.vanilla.mentalout.vat.MentalOutContent.EXTERIOR_VAT_TILE,
                cn.academy.ability.vanilla.mentalout.vat.client.RenderExteriorVat::new);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.SOLAR_GEN, ctx -> cn.academy.client.render.block.RenderSolarGen.instance);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.WINDGEN_BASE, ctx -> cn.academy.client.render.block.RenderWindGenBase.renderer);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.WINDGEN_MAIN, ctx -> cn.academy.client.render.block.RenderWindGenMain.instance);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.WINDGEN_PILLAR, ctx -> cn.academy.client.render.block.RenderWindGenPillar.instance);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.PHASE_GEN, ctx -> cn.academy.client.render.block.RenderPhaseGen.instance);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.CAT_ENGINE, ctx -> cn.academy.client.render.block.RenderCatEngine.instance);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.IMAG_PHASE, ctx -> cn.academy.client.render.block.RenderImagPhaseLiquid.instance);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.DEVELOPER_NORMAL, ctx -> cn.academy.client.render.block.RenderDeveloperNormal.instance);
        net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(
                cn.academy.block.ACTileEntities.DEVELOPER_ADVANCED, ctx -> cn.academy.client.render.block.RenderDeveloperAdvanced.instance);
    }

    /**
     * The phase liquid: Forge drew it with its still / flowing textures ("academy:blocks/black") in the translucent
     * layer (BlockFluidBase#getBlockLayer); the effect is RenderImagPhaseLiquid.
     */
    private static void registerFluidRenders() {
        net.minecraft.util.Identifier black = net.minecraft.util.Identifier.of("academy", "blocks/black");
        net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry.INSTANCE.register(
                cn.academy.block.block.ACFluids.STILL, cn.academy.block.block.ACFluids.FLOWING,
                new net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler(black, black));
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putFluids(
                net.minecraft.client.render.RenderLayer.getTranslucent(),
                cn.academy.block.block.ACFluids.STILL, cn.academy.block.block.ACFluids.FLOWING);
    }

    /** @RegClientContext classes of the original (no annotation scan in the port). */
    private static void registerClientContexts() {
        cn.academy.ability.context.RegClientContext.Impl.register(
                cn.academy.ability.vanilla.electromaster.skill.ArcGen.ArcGenContextC.class,
                cn.academy.ability.vanilla.electromaster.skill.MagManip.MagManipContextC.class,
                cn.academy.ability.vanilla.electromaster.skill.IntensifyContextC.class,
                cn.academy.ability.vanilla.electromaster.skill.ChargingContextC.class,
                cn.academy.ability.vanilla.electromaster.skill.MovementContextC.class,
                cn.academy.ability.vanilla.electromaster.skill.MDContextC.class,
                cn.academy.ability.vanilla.electromaster.skill.ThunderBoltContextC.class,
                cn.academy.ability.vanilla.electromaster.skill.ThunderClapContextC.class,
                // Meltdowner
                cn.academy.ability.vanilla.meltdowner.skill.MDContextC.class,
                cn.academy.ability.vanilla.meltdowner.skill.EMContextC.class,
                cn.academy.ability.vanilla.meltdowner.skill.JEContextC.class,
                cn.academy.ability.vanilla.meltdowner.skill.RBContextC.class,
                cn.academy.ability.vanilla.meltdowner.skill.BasicMRContextC.class,
                cn.academy.ability.vanilla.meltdowner.skill.ExpertMRContextC.class,
                cn.academy.ability.vanilla.meltdowner.skill.LuckMRContextC.class,
                // Teleporter
                cn.academy.ability.vanilla.teleporter.skill.MTContextC.class,
                cn.academy.ability.vanilla.teleporter.skill.FleshRipping.FRContextC.class,
                cn.academy.ability.vanilla.teleporter.skill.ShiftTeleport.STContextC.class,
                cn.academy.ability.vanilla.teleporter.skill.ThreateningTeleport.TTContextC.class,
                // Vector manipulation
                cn.academy.ability.vanilla.vecmanip.skill.BloodRetroContextC.class,
                cn.academy.ability.vanilla.vecmanip.skill.VecAccelContextC.class,
                cn.academy.ability.vanilla.vecmanip.skill.VecDeviationContextC.class,
                cn.academy.ability.vanilla.vecmanip.skill.VecReflectionContextC.class,
                cn.academy.ability.vanilla.vecmanip.skill.GroundshockContextC.class,
                cn.academy.ability.vanilla.vecmanip.skill.StormWingContextC.class,
                cn.academy.ability.vanilla.vecmanip.skill.PlasmaCannonContextC.class,
                cn.academy.ability.vanilla.vecmanip.skill.ShockContextC.class,
                cn.academy.ability.vanilla.vecmanip.skill.BlastwaveContextC.class
        );
        // Mental Out (not part of the original mod)
        cn.academy.ability.context.RegClientContext.Impl.register(
                cn.academy.ability.vanilla.mentalout.client.MentalOutClientContexts.all());
    }

    /**
     * Client-side @StateEventCallback / @RegAuxGui registrations of the original that need the GL context.
     */
    private static void onClientStarted() {
        ClientResources.__preInit();

        ACHud.init();
        CPBar.init();
        KeyHintUI.init();
        cn.academy.client.gui.NotifyUI.init();
        // Media: covers of the external medias (MediaManagerInit), MediaAuxGui
        cn.academy.misc.media.MediaManagerClient.loadCovers();
        cn.academy.misc.media.MediaAuxGui.init();
        PresetEditUI.__init();
        RegAuxGui.Impl.register(BackgroundMask.class);
    }

    @SubscribeEvent
    public void onClientDisconnectionFromServer(ClientDisconnectionFromServerEvent e) {
        AcademyCraft.config.save();
    }
}
