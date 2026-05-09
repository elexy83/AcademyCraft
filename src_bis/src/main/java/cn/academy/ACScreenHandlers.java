package cn.academy;

import cn.academy.block.screen.ImagFusorScreenHandler;
import cn.academy.block.screen.MetalFormerScreenHandler;
import cn.academy.block.tileentity.TileImagFusor;
import cn.academy.block.tileentity.TileMetalFormer;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.math.BlockPos;

/** Registers ScreenHandlerType instances for AC machine GUIs. */
public final class ACScreenHandlers {

    public static ExtendedScreenHandlerType<MetalFormerScreenHandler, BlockPos> METAL_FORMER;
    public static ExtendedScreenHandlerType<ImagFusorScreenHandler,   BlockPos> IMAG_FUSOR;

    private ACScreenHandlers() {}

    public static void register() {
        METAL_FORMER = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("metal_former"),
                new ExtendedScreenHandlerType<>(
                        (syncId, inv, pos) -> {
                            BlockEntity be = inv.player.getWorld().getBlockEntity(pos);
                            return new MetalFormerScreenHandler(syncId, inv,
                                    be instanceof TileMetalFormer t ? t : null);
                        },
                        BlockPos.PACKET_CODEC
                )
        );

        IMAG_FUSOR = Registry.register(
                Registries.SCREEN_HANDLER,
                AcademyCraft.id("imag_fusor"),
                new ExtendedScreenHandlerType<>(
                        (syncId, inv, pos) -> {
                            BlockEntity be = inv.player.getWorld().getBlockEntity(pos);
                            return new ImagFusorScreenHandler(syncId, inv,
                                    be instanceof TileImagFusor t ? t : null);
                        },
                        BlockPos.PACKET_CODEC
                )
        );
    }
}
