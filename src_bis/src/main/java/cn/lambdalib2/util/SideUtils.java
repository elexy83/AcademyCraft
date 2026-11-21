package cn.lambdalib2.util;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.List;

/**
 * Port of LambdaLib2 SideUtils.
 * <p>
 * The effective (logical) side is determined by the current thread, exactly like Forge's
 * FMLCommonHandler#getEffectiveSide: the client main thread is CLIENT, anything else (the integrated
 * or dedicated server thread) is SERVER.
 * <p>
 * Dimension ints of 1.12 are replaced by world registry key identifiers.
 */
public class SideUtils {

    private static final boolean CLIENT_ENV = FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;

    private static MinecraftServer server;

    /** Called by LambdaLib2 when a server starts / stops. */
    public static void setServer(MinecraftServer s) {
        server = s;
    }

    public static MinecraftServer getServer() {
        return server;
    }

    // API
    public static Side getRuntimeSide() {
        if (!CLIENT_ENV) {
            return Side.SERVER;
        }
        return SideUtilsClient.isClientThread() ? Side.CLIENT : Side.SERVER;
    }

    public static boolean isClient() {
        return getRuntimeSide().isClient();
    }

    public static boolean isClientEnvironment() {
        return CLIENT_ENV;
    }

    public static World getWorld(Identifier dimension) {
        if (isClient()) {
            return SideUtilsClient.getWorld(dimension);
        } else {
            if (server == null) return null;
            return server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        }
    }

    public static Identifier getDimension(World world) {
        return world.getRegistryKey().getValue();
    }

    /**
     * @return The dynamic registries of the current logical side (needed to (de)serialize ItemStacks in 1.21).
     */
    public static RegistryWrapper.WrapperLookup getRegistries() {
        if (isClient()) {
            return SideUtilsClient.getRegistries();
        }
        return server.getRegistryManager();
    }

    public static PlayerEntity getThePlayer() {
        if (isClient()) {
            return SideUtilsClient.getThePlayer();
        }
        return null;
    }

    public static PlayerEntity findPlayerOnServer(String name) {
        if (isClient() || server == null) {
            return null;
        }
        return server.getPlayerManager().getPlayer(name);
    }

    public static PlayerEntity[] getPlayerListOnServer() {
        if (isClient() || server == null) {
            return new PlayerEntity[0];
        }
        List<? extends PlayerEntity> list = server.getPlayerManager().getPlayerList();
        return list.toArray(new PlayerEntity[0]);
    }

}
