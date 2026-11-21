package cn.academy.mixin;

import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The goal selectors of a mob, for the goals of Mental Out's controlled mobs. */
@Mixin(MobEntity.class)
public interface MobEntityAccessor {

    @Accessor("goalSelector")
    GoalSelector ac$getGoalSelector();

    @Accessor("targetSelector")
    GoalSelector ac$getTargetSelector();

}
