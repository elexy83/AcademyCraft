package cn.academy.entity;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Interface for ray/beam visual entities. Used by renderers.
 * Original: IRay.java (Forge 1.12.2) — dropped LambdaLib2 ViewOptimize dependency.
 */
public interface IRay {
    void onRenderTick();
    Vec3d getRayPosition();
    boolean needsViewOptimize();
    double getLength();
    double getAlpha();
    double getGlowAlpha();
    double getStartFix();
    double getWidth();
    PlayerEntity getPlayer();
}
