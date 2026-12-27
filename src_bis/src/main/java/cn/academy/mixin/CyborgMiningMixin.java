package cn.academy.mixin;

import cn.academy.cyborg.Micromanipulator;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Cyborg parts (CYBORG.md): crouching, the bare hand of a Micromanipulator takes the blocks out whole. */
@Mixin(ServerPlayerInteractionManager.class)
public abstract class CyborgMiningMixin {

    @Shadow
    @Final
    protected ServerPlayerEntity player;

    @ModifyArg(method = "tryBreakBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;afterBreak(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/item/ItemStack;)V"), index = 5)
    private ItemStack ac$micromanipulatorTool(ItemStack tool) {
        return Micromanipulator.tool(player, tool);
    }

}
