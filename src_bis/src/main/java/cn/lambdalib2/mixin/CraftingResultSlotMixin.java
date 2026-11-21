package cn.lambdalib2.mixin;

import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.forge.PlayerEvent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.RecipeInputInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.CraftingResultSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * FMLCommonHandler#firePlayerCraftingEvent: SlotCrafting#onCrafting posted the ItemCraftedEvent right after
 * ItemStack#onCrafting, when something was crafted.
 */
@Mixin(CraftingResultSlot.class)
public abstract class CraftingResultSlotMixin {

    @Shadow @Final private PlayerEntity player;

    @Shadow @Final private RecipeInputInventory input;

    @Inject(method = "onCrafted(Lnet/minecraft/item/ItemStack;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;onCraftByPlayer(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/PlayerEntity;I)V",
            shift = At.Shift.AFTER))
    private void ll2$postItemCrafted(ItemStack stack, CallbackInfo ci) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(player, stack, input));
    }
}
