package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.client.render.util.IHandRenderer;
import cn.academy.client.render.util.VanillaHandRenderer;
import cn.academy.datapart.HandRenderOverrideData;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.vis.CompTransform;
import net.minecraft.entity.player.PlayerEntity;

/**
 * First person hand of Mental Out (client only): the hand raises the remote control and points it forward, then
 * presses it. Either a quick press (instant skills) or a held pose during an incantation.
 */
public class RemoteHand implements IHandRenderer {

    private static final double RAISE = 0.12, PRESS = 0.1, LOWER = 0.2;

    private final PlayerEntity player;
    private final boolean held;
    private final double start;
    private final CompTransform transform = new CompTransform();
    /** Held pose: when the key was released, and whether it was a cast (press) or a cancel. */
    private double releaseTime = -1;
    private boolean pressOnRelease;

    private RemoteHand(PlayerEntity player, boolean held) {
        this.player = player;
        this.held = held;
        this.start = GameTimer.getTime();
    }

    /** A quick press of the remote (instant skills). */
    public static RemoteHand press(PlayerEntity player) {
        RemoteHand hand = new RemoteHand(player, false);
        HandRenderOverrideData.get(player).addInterrupt(hand);
        return hand;
    }

    /** The remote held forward until {@link #release(boolean)} (incantations). */
    public static RemoteHand hold(PlayerEntity player) {
        RemoteHand hand = new RemoteHand(player, true);
        HandRenderOverrideData.get(player).addInterrupt(hand);
        return hand;
    }

    public void release(boolean press) {
        if (releaseTime < 0) {
            releaseTime = GameTimer.getTime();
            pressOnRelease = press;
        }
    }

    private static double smooth(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    @Override
    public void renderHand(float partialTicks) {
        double now = GameTimer.getTime();
        double raise, press = 0;
        boolean done = false;
        if (!held) {
            double t = now - start;
            raise = t < RAISE + PRESS ? smooth(t / RAISE) : 1 - smooth((t - RAISE - PRESS) / LOWER);
            if (t > RAISE) {
                press = Math.sin(Math.min(1, (t - RAISE) / PRESS) * Math.PI);
            }
            done = t > RAISE + PRESS + LOWER;
        } else {
            raise = smooth((now - start) / 0.18);
            if (releaseTime >= 0) {
                double t = now - releaseTime;
                double pressTime = pressOnRelease ? PRESS : 0;
                if (pressOnRelease && t < PRESS) {
                    press = Math.sin(t / PRESS * Math.PI);
                }
                raise *= 1 - smooth((t - pressTime) / LOWER);
                done = t > pressTime + LOWER;
            }
        }

        transform.setTransform(-0.02 * raise, 0.12 * raise, -0.06 * raise - 0.08 * press);
        transform.setRotation(-20 * raise + 8 * press, 0, 0);
        VanillaHandRenderer.renderHand(partialTicks, transform);

        if (done) {
            HandRenderOverrideData.get(player).stopInterrupt(this);
        }
    }

}
