package cn.lambdalib2.mixin;

import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.forge.PlayerEvent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * FMLCommonHandler#firePlayerItemPickupEvent: EntityItem#onCollideWithPlayer posted the ItemPickupEvent with a copy of
 * the stack (taken before the insertion) whose count is the picked up amount, before EntityPlayer#onItemPickup.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {

    @Unique
    private ItemStack ll2$pickupClone = ItemStack.EMPTY;

    @Inject(method = "onPlayerCollision", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerInventory;insertStack(Lnet/minecraft/item/ItemStack;)Z"))
    private void ll2$copyBeforePickup(PlayerEntity player, CallbackInfo ci) {
        ll2$pickupClone = ((ItemEntity) (Object) this).getStack().copy();
    }

    @Inject(method = "onPlayerCollision", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;sendPickup(Lnet/minecraft/entity/Entity;I)V"))
    private void ll2$postItemPickup(PlayerEntity player, CallbackInfo ci) {
        ItemStack clone = ll2$pickupClone;
        ll2$pickupClone = ItemStack.EMPTY;
        clone.setCount(clone.getCount() - ((ItemEntity) (Object) this).getStack().getCount());
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemPickupEvent(player, (ItemEntity) (Object) this, clone));
    }
}
