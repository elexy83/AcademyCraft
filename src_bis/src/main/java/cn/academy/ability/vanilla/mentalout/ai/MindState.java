package cn.academy.ability.vanilla.mentalout.ai;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;

import java.util.UUID;

/**
 * The Mental Out state of a mob (server side). Times are world times (World#getTime).
 * Only the control (owner + mode) is saved with the mob; the other effects are short and live in memory.
 */
public final class MindState {

    public static final int MODE_NONE = 0, MODE_FOLLOW = 1, MODE_GUARD = 2;
    public static final int FORCED_SCRAMBLE = 1, FORCED_COMMON_ENEMY = 2;

    // Memory Wipe: the caster that the mob can't target again until forgetUntil
    UUID forgetCaster;
    long forgetUntil;

    // Mind Scramble / Common Enemy: the target the mob must attack until forcedUntil
    LivingEntity forcedTarget;
    /** The forced target's uuid: saved, and resolved again after the mob is loaded. */
    UUID forcedTargetId;
    long forcedUntil;
    int forcedKind;
    UUID forcedBy;
    double forcedRadius;

    // Mental Crash / Exterior
    long frozenUntil;
    /**
     * While the mob is frozen or has a forced target, when its star must come back (MOEffects.back) and its freeze be
     * told again to the players around (not saved: sent again once loaded).
     */
    long nextBack;

    // Mind Leash / Queen's Guard (saved)
    UUID owner;
    int mode = MODE_NONE;
    boolean brainDriven;
    Goal followGoal, guardTargetGoal, guardAttackGoal;

    /** Set while Mental Out itself changes the mob's target (bypasses the target filter). */
    boolean bypass;

    public int getMode() {
        return mode;
    }

    public UUID getOwner() {
        return owner;
    }

    public boolean isFrozen(long now) {
        return frozenUntil > now;
    }

    boolean hasTemporaryEffect(long now) {
        return frozenUntil > now || forcedTarget != null || forcedTargetId != null ||
                (forgetCaster != null && forgetUntil > now);
    }

}
