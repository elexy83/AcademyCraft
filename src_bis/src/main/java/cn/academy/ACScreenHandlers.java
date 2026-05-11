package cn.academy;

import cn.academy.block.screen.*;
import cn.academy.block.tileentity.*;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.math.BlockPos;

/** Registers ScreenHandlerType instances for AC machine GUIs. */
public final class ACScreenHandlers {

    public static ExtendedScreenHandlerType<MetalFormerScreenHandler, BlockPos> METAL_FORMER;
    public static ExtendedScreenHandlerType<ImagFusorScreenHandler,   BlockPos> IMAG_FUSOR;
    public static ExtendedScreenHandlerType<NodeScreenHandler,        BlockPos> NODE;
    public static ExtendedScreenHandlerType<MatrixScreenHandler,      BlockPos> MATRIX;
    public static ExtendedScreenHandlerType<SolarGenScreenHandler,    BlockPos> SOLAR_GEN;
    public static ExtendedScreenHandlerType<DeveloperScreenHandler,   BlockPos> DEVELOPER;
    public static ScreenHandlerType<PresetEditScreenHandler> PRESET_EDIT;

    private ACScreenHandlers() {}

    public static void register() {
        METAL_FORMER = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("metal_former"),
                new ExtendedScreenHandlerType<>(MetalFormerScreenHandler::new, BlockPos.PACKET_CODEC)
        );

        IMAG_FUSOR = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("imag_fusor"),
                new ExtendedScreenHandlerType<>(ImagFusorScreenHandler::new, BlockPos.PACKET_CODEC)
        );

        NODE = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("node"),
                new ExtendedScreenHandlerType<>(
                        (syncId, inv, pos) -> new NodeScreenHandler(syncId, inv, (TileNode) inv.player.getWorld().getBlockEntity(pos)),
                        BlockPos.PACKET_CODEC)
        );

        MATRIX = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("matrix"),
                new ExtendedScreenHandlerType<>((syncId, inv, pos) -> new MatrixScreenHandler(syncId, inv), BlockPos.PACKET_CODEC)
        );

        SOLAR_GEN = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("solar_gen"),
                new ExtendedScreenHandlerType<>(
                        (syncId, inv, pos) -> new SolarGenScreenHandler(syncId, inv, (TileSolarGen) inv.player.getWorld().getBlockEntity(pos)),
                        BlockPos.PACKET_CODEC)
        );

        DEVELOPER = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("developer"),
                new ExtendedScreenHandlerType<>(
                        (syncId, inv, pos) -> new DeveloperScreenHandler(syncId, inv, (TileDeveloper) inv.player.getWorld().getBlockEntity(pos)),
                        BlockPos.PACKET_CODEC)
        );

        PRESET_EDIT = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("preset_edit"),
                new ScreenHandlerType<>(PresetEditScreenHandler::new, net.minecraft.resource.featuretoggle.FeatureFlags.VANILLA_FEATURES)
        );
    }
}
