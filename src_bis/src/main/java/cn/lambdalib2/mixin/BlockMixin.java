package cn.lambdalib2.mixin;

import cn.lambdalib2.util.LegacyTranslationKey;
import net.minecraft.block.Block;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.12 translation keys for blocks (see {@link LegacyTranslationKey}): Block#setTranslationKey(key) gave the key
 * "tile." + key, and the name was translated from that key + ".name" (Block#getLocalizedName). Block items use the
 * block's key, like 1.12's ItemBlock.
 */
@Mixin(Block.class)
public abstract class BlockMixin implements LegacyTranslationKey {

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

    @Inject(method = "getTranslationKey()Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private void ll2$legacyTranslationKey(CallbackInfoReturnable<String> cir) {
        if (ll2$legacyKey != null) {
            cir.setReturnValue("tile." + ll2$legacyKey);
        }
    }

    @Inject(method = "getName()Lnet/minecraft/text/MutableText;", at = @At("HEAD"), cancellable = true)
    private void ll2$legacyName(CallbackInfoReturnable<MutableText> cir) {
        if (ll2$legacyKey != null) {
            cir.setReturnValue(Text.translatable("tile." + ll2$legacyKey + ".name"));
        }
    }
}
