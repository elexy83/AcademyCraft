package cn.lambdalib2.util;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Client half of {@link SideUtils} (the original ClientProxy inner class). Only loaded in a client environment.
 */
final class SideUtilsClient {

    private SideUtilsClient() {}

    static boolean isClientThread() {
        // The render thread is set (Main) before MinecraftClient is constructed. MinecraftClient#isOnThread can't be
        // used during mod initialization: Fabric runs the mod initializers inside the client constructor, just before
        // the client stores its thread (FMLCommonHandler#getEffectiveSide said CLIENT there).
        return RenderSystem.isOnRenderThread() || MinecraftClient.getInstance() == null
                || MinecraftClient.getInstance().isOnThread();
    }

    static World getWorld(Identifier dimension) {
        World theWorld = MinecraftClient.getInstance().world;
        if (theWorld != null && theWorld.getRegistryKey().getValue().equals(dimension)) {
            return theWorld;
        } else {
            return null;
        }
    }

    static PlayerEntity getThePlayer() {
        return MinecraftClient.getInstance().player;
    }

    static RegistryWrapper.WrapperLookup getRegistries() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) {
            return mc.world.getRegistryManager();
        }
        return mc.getNetworkHandler().getRegistryManager();
    }
}
