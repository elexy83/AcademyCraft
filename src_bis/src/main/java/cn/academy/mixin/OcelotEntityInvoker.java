package cn.academy.mixin;

import net.minecraft.entity.passive.OcelotEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The trust of an ocelot, for Mental Out's Affection Implant. */
@Mixin(OcelotEntity.class)
public interface OcelotEntityInvoker {

    @Invoker("isTrusting")
    boolean ac$isTrusting();

    @Invoker("setTrusting")
    void ac$setTrusting(boolean trusting);

}
