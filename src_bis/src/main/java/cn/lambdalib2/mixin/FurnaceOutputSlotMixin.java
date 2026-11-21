package cn.lambdalib2.mixin;

import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.forge.PlayerEvent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.FurnaceOutputSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FMLCommonHandler#firePlayerSmeltedEvent: posted at the end of SlotFurnaceOutput#onCrafting. */
@Mixin(FurnaceOutputSlot.class)
public abstract class FurnaceOutputSlotMixin {

    @Shadow @Final private PlayerEntity player;

    @Inject(method = "onCrafted(Lnet/minecraft/item/ItemStack;)V", at = @At("TAIL"))
    private void ll2$postItemSmelted(ItemStack stack, CallbackInfo ci) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.ItemSmeltedEvent(player, stack));
    }
}
