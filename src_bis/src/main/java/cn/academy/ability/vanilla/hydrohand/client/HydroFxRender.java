package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.HydroMotion.V3;
import cn.academy.ability.vanilla.hydrohand.entity.EntityHydroFx;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.render.entity.EntityRendererFactory;

import java.util.ArrayList;
import java.util.List;

import static cn.academy.ability.vanilla.hydrohand.HydroMotion.*;

/** Draws the Hydro Hand effects not held by a player's currents (EntityHydroFx) in the chosen water. */
public class HydroFxRender extends LegacyEntityRender<EntityHydroFx> {

    /** Rain Barrage: the needles' speed (blocks a second) and the time a drop takes to turn to its target. */
    public static final double V10 = 16.0, TURN10 = 0.12;

    public HydroFxRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntityHydroFx e, double x, double y, double z, float yaw, float partialTicks) {
        double age = GameTimer.getTime() - e.t0;
        if (age < 0) {
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Water.Sink s = new Water.Sink(e.getLerpedPos(partialTicks), currentLight);
        switch (e.kind) {
            case EntityHydroFx.BURST -> s.burst(Currents.sheet(e.at), Currents.sheet(e.axis).norm(), e.scale, age, e.seed,
                    e.swirls, e.drops, e.life, e.floor);
            case EntityHydroFx.BALL -> ball(s, e, age);
            case EntityHydroFx.NEEDLE -> needle(s, e, age);
            default -> {}
        }
        s.flush(currentVertexConsumers, GL11.getMatrices().peek().getPositionMatrix());
        GL11.glPopMatrix();
    }

    /** The ball bursting (animatic.py ball_frame()): the big hit, drops falling, the ground wet under it. */
    private static void ball(Water.Sink s, EntityHydroFx e, double age) {
        V3 c = Currents.sheet(e.at), d = Currents.sheet(e.axis).norm();
        s.burst(c, d, 1.6, age, e.seed, 7, 22, 0.6, e.floor);
        s.fallingDrops(c, age, e.seed + 9, 16, 2.6, 0.2, 1.2, 0.012, 0.024, null, 1.4, e.floor);
        if (c.z - e.floor < 3) {
            V3 lv = d.level();
            V3 w = lv.len() > 1e-3 ? lv.norm().mul(0.3) : V3.ZERO;
            s.wet(v(c.x + w.x, c.y + w.y, e.floor), 1.0, ease((age - 0.25) / 0.4), e.seed + 3,
                    (float) (1 - ease((age - 3.0) / 1.0)));
        }
    }

    /**
     * A needle of the rain (animatic2.py needle(), splash()): the falling drop brakes, stops and turns to its target
     * (0.12 s), flies into it at 16 blocks a second leaving a white line, and hits: a small see-through skirt with its
     * white rim, opening and closing, a few drops.
     */
    private static void needle(Water.Sink s, EntityHydroFx e, double age) {
        V3 S = Currents.sheet(e.from), hit = Currents.sheet(e.at), into = Currents.sheet(e.into).norm();
        V3 d = hit.sub(S).norm();
        double D = hit.dist(S), tHit = TURN10 + D / V10;
        if (age < TURN10) {
            double u = age / TURN10, k = ease(u);
            V3 axis = V3.Z.mul(-(1 - k)).add(d, k).norm();
            double r = lerp(0.012, 0.024, k), len = lerp(0.2, 0.16, k);
            s.drop(S.add(0, 0, 0.12 * (1 - u) * (1 - u)), r, axis, len / r);
        } else if (age < tHit) {
            V3 head = S.add(d, V10 * (age - TURN10));
            s.drop(head.sub(d.mul(0.12)), 0.024, d, 0.16 / 0.024);
            double tail = Math.min(0.8, head.dist(S));
            if (tail > 0.3) {
                List<V3> pts = new ArrayList<>(11);
                for (int i = 10; i >= 0; --i) {
                    pts.add(head.sub(d.mul(0.24 + (tail - 0.24) * i / 10)));
                }
                s.white(pts, u -> 0.004 + 0.008 * u, Water.L_FLAT, 0.8f, 6, false);
            }
        }
        double a = age - tHit;
        if (a < 0 || a > 0.7) {
            return;
        }
        V3 c = hit.sub(into.mul(0.01));
        double open = ease(a / 0.06) * (1 - ease((a - 0.15) / 0.2));
        if (open > 0.05) {
            double r = 0.08 * (0.5 + 0.5 * open);
            List<V3> rim = s.crown(c, into, 0.012, r, r * 0.35, 24, 4, 0.35, e.seed, 1);
            double ro = 0.01 * open;
            s.white(rim, u -> ro, Water.L_SPRAY, 1, 6, false);
        }
        s.fallingDrops(c.sub(into.mul(0.02)), a, e.seed, 5, 1.6, 0, 0, 0.008, 0.013, Water.basis(into), 0.6, e.floor);
    }

}
