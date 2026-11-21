package cn.lambdalib2.registry.mc.gui;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.function.Supplier;

/**
 * Port of LambdaLib2 GuiHandlerBase over Fabric's {@link ExtendedScreenHandlerType}: the block position is the
 * opening data, like {@code player.openGui(mod, id, world, x, y, z)} of 1.12.
 * <p>
 * 1.21 screen handlers need their type and sync id in their constructor. The containers built inside
 * {@link #getServerContainer} / {@link #getClientContainer} take them from {@link #openingType()} /
 * {@link #openingSyncId()}, which are set while these methods run.
 * <p>
 * {@link #getClientContainer} returns the screen (a HandledScreen built around its container), as the original
 * returned the GuiContainer.
 */
public abstract class GuiHandlerBase {

    private record Opening(ScreenHandlerType<?> type, int syncId) {}

    private static final ThreadLocal<Opening> opening = new ThreadLocal<>();

    ExtendedScreenHandlerType<ScreenHandler, BlockPos> type;

    /*
     * API for registry part.
     */

    void init(Identifier id) {
        type = Registry.register(Registries.SCREEN_HANDLER, id, new ExtendedScreenHandlerType<>(
                (syncId, inv, pos) -> GuiHandlerBaseClient.createClientHandler(this, syncId, inv, pos),
                BlockPos.PACKET_CODEC));
    }

    public ScreenHandlerType<ScreenHandler> getType() {
        return type;
    }

    /*
     * API for external call.
     */

    /**
     * Open a gui container. Should be called on SERVER ONLY.
     * Side check is enforced.
     */
    public final void openGuiContainer(PlayerEntity player, World world, int x, int y, int z) {
        if (!world.isClient) {
            player.openHandledScreen(new ExtendedScreenHandlerFactory<BlockPos>() {
                @Override
                public BlockPos getScreenOpeningData(ServerPlayerEntity serverPlayer) {
                    return new BlockPos(x, y, z);
                }

                @Override
                public Text getDisplayName() {
                    return Text.empty();
                }

                @Override
                public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity p) {
                    return withOpening(type, syncId, () -> (ScreenHandler) getServerContainer(p, world, x, y, z));
                }
            });
        }
    }

    /** Type of the screen handler being opened (for the container constructors). */
    public static ScreenHandlerType<?> openingType() {
        Opening o = opening.get();
        if (o == null) {
            throw new IllegalStateException("No GUI is being opened");
        }
        return o.type;
    }

    /** Sync id of the screen handler being opened (for the container constructors). */
    public static int openingSyncId() {
        Opening o = opening.get();
        if (o == null) {
            throw new IllegalStateException("No GUI is being opened");
        }
        return o.syncId;
    }

    static <T> T withOpening(ScreenHandlerType<?> type, int syncId, Supplier<T> supplier) {
        Opening prev = opening.get();
        opening.set(new Opening(type, syncId));
        try {
            return supplier.get();
        } finally {
            opening.set(prev);
        }
    }

    /*
     * GUI/Container generation
     */

    /** Client only: returns the screen (HandledScreen), or null. */
    protected abstract Object getClientContainer(PlayerEntity player, World world, int x, int y, int z);

    /** Returns the container (ScreenHandler), or null to open nothing. */
    protected abstract Object getServerContainer(PlayerEntity player, World world, int x, int y, int z);
}
