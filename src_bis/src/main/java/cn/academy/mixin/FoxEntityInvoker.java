package cn.academy.mixin;

import net.minecraft.entity.passive.FoxEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.UUID;

/** The trust of a fox, for Mental Out's Affection Implant. */
@Mixin(FoxEntity.class)
public interface FoxEntityInvoker {

    @Invoker("getTrustedUuids")
    List<UUID> ac$getTrustedUuids();

    @Invoker("addTrustedUuid")
    void ac$addTrustedUuid(UUID uuid);

}
