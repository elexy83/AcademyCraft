package cn.lambdalib2.mixin;

import cn.lambdalib2.util.LegacyTranslationKey;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.12 translation keys for items (see {@link LegacyTranslationKey}).
 */
@Mixin(Item.class)
public abstract class ItemMixin implements LegacyTranslationKey {

    @Unique
    private String ll2$legacyKey;

    @Override
    public void ll2$setTranslationKey(String key) {
        ll2$legacyKey = key;
    }

    @Override
    public String ll2$getLegacyTranslationKey() {
        return ll2$legacyKey;
    }

    /** Item#getTranslationKey of 1.12: "item." + translationKey. */
    @Inject(method = "getTranslationKey()Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private void ll2$legacyTranslationKey(CallbackInfoReturnable<String> cir) {
        if (ll2$legacyKey != null) {
            cir.setReturnValue("item." + ll2$legacyKey);
        }
    }

    /** Item#getItemStackDisplayName of 1.12: translation of getTranslationKey(stack) + ".name". */
    @Inject(method = "getName(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/text/Text;", at = @At("HEAD"), cancellable = true)
    private void ll2$legacyStackName(ItemStack stack, CallbackInfoReturnable<Text> cir) {
        if (ll2$legacyKey != null) {
            cir.setReturnValue(Text.translatable(((Item) (Object) this).getTranslationKey(stack) + ".name"));
        }
    }

    @Inject(method = "getName()Lnet/minecraft/text/Text;", at = @At("HEAD"), cancellable = true)
    private void ll2$legacyName(CallbackInfoReturnable<Text> cir) {
        if (ll2$legacyKey != null) {
            cir.setReturnValue(Text.translatable(((Item) (Object) this).getTranslationKey() + ".name"));
        }
    }
}
