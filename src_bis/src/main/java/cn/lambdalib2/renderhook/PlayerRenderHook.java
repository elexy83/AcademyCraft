package cn.lambdalib2.renderhook;

import cn.lambdalib2.util.GameTimer;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Port of LambdaLib2 PlayerRenderHook (client only): something drawn attached to a player (e.g. hand effects).
 */
public abstract class PlayerRenderHook {

    PlayerEntity player;
    boolean disposed;
    double createTime = GameTimer.getTime();

    public void renderHand(boolean firstPerson) {}

    public void dispose() {
        disposed = true;
    }

    public final PlayerEntity getPlayer() {
        return player;
    }

    protected double getElapsedTime() {
        return GameTimer.getTime() - createTime;
    }

}
