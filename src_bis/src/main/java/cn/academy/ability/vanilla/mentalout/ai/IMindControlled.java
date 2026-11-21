package cn.academy.ability.vanilla.mentalout.ai;

import org.jetbrains.annotations.Nullable;

/**
 * Implemented by every MobEntity (cn.academy.mixin.MobEntityMixin): the Mental Out state of a mob.
 */
public interface IMindControlled {

    /** @return the state, or null if Mental Out never touched this mob */
    @Nullable
    MindState ac$getMindState();

    MindState ac$getOrCreateMindState();

}
