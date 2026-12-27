package cn.academy.ability.vanilla.vecmanip.skill;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.List;

/**
 * Port addition: a projectile of the added content (not part of the original mod) that knows when VecManip handled
 * it. Sent back by a Vector Reflection, it stops homing in on its target and can hit its shooter and his side; a mob's
 * projectile becomes the reflecting player's (like a projectile deflected in vanilla 1.21). Stopped by a Vector
 * Deviation, it stops homing in.
 */
public interface IVecReflectable {

    /** Sent back toward where the player looks (on the server, and on the clients that see the reflection). */
    void onVecReflected(PlayerEntity by);

    /** Stopped by the player's Vector Deviation (on the server). */
    default void onVecStopped(PlayerEntity by) {}

    /**
     * Whether it is flying: otherwise (a block that a telekinetic still holds) VecManip leaves it alone, and looks at it
     * again once it is thrown.
     */
    default boolean isVecFlying() {
        return true;
    }

    /** Takes what isn't flying yet out of the entities that a reflection or a deviation is about to look at. */
    static void skipHeld(List<Entity> entities) {
        entities.removeIf(e -> e instanceof IVecReflectable r && !r.isVecFlying());
    }

}
