package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.entity.EntityHydroFx;
import cn.academy.ability.vanilla.hydrohand.entity.EntitySerpents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The client side of HydroEffects: what the player's currents do (Currents, held by his EntitySerpents), and the
 * effects left in the world (EntityHydroFx).
 */
public final class HydroEffectsClient {

    private HydroEffectsClient() {}

    private static int seeds;

    private static Currents currents(PlayerEntity player) {
        EntitySerpents e = HydroClient.serpentsOf(player);
        return e == null || e.currents == null || e.currents.endStart >= 0 ? null : e.currents;
    }

    private static EntityHydroFx fx(int kind, Vec3d at, double duration) {
        World world = MinecraftClient.getInstance().world;
        EntityHydroFx e = new EntityHydroFx(world, kind);
        e.setPosition(at);
        e.at = at;
        e.duration = duration;
        e.seed = ++seeds * 7919;
        e.floor = Currents.floor(Currents.sheet(at));
        return e;
    }

    private static void spawn(EntityHydroFx e) {
        if (e.getWorld() != null) {
            e.getWorld().spawnEntity(e);
        }
    }

    public static void dismiss(PlayerEntity player) {
        EntitySerpents serpents = HydroClient.serpentsOf(player);
        if (serpents != null) {
            serpents.markEnd(EntitySerpents.END_DISMISS); // they dive back into the bucket
        }
    }

    public static void collapse(PlayerEntity player) {
        EntitySerpents serpents = HydroClient.serpentsOf(player);
        if (serpents != null) {
            serpents.markEnd(EntitySerpents.END_COLLAPSE); // they fall apart into drops
        }
    }

    public static void strike(PlayerEntity player, Entity target, int kind, int hitTicks) {
        Currents c = currents(player);
        if (c != null) {
            c.strike(target, kind, hitTicks);
        } else {
            hitLater(target, hitTicks, 1.0f);
        }
    }

    public static void rush(PlayerEntity player, Entity target, String kinds, int firstTicks, int gapTicks) {
        Currents c = currents(player);
        if (c != null) {
            c.rush(target, kinds, firstTicks, gapTicks);
        } else {
            for (int j = 0; j < kinds.length(); ++j) {
                hitLater(target, firstTicks + gapTicks * j, 0.6f);
            }
        }
    }

    /** A hit with no current to show it (the player's currents not seen here): only its splash, when it hits. */
    private static void hitLater(Entity target, int ticks, float scale) {
        Vec3d at = target.getPos().add(0, target.getHeight() * 0.6, 0);
        EntityHydroFx e = fx(EntityHydroFx.BURST, at, 1.3);
        e.t0 += ticks / 20.0;
        e.scale = scale;
        boolean small = scale < 1;
        e.swirls = small ? 5 : 6;
        e.drops = small ? 8 : 14;
        e.life = small ? 0.4f : 0.5f;
        spawn(e);
    }

    public static void burst(Vec3d at, Vec3d axis, float scale, int swirls, int drops, float life) {
        EntityHydroFx e = fx(EntityHydroFx.BURST, at, 1.3);
        e.axis = axis;
        e.scale = scale;
        e.swirls = swirls;
        e.drops = drops;
        e.life = life;
        spawn(e);
    }

    public static void ballBurst(Vec3d at, Vec3d axis) {
        EntityHydroFx e = fx(EntityHydroFx.BALL, at, 4.1);
        e.axis = axis;
        spawn(e);
    }

    public static void typhoon(PlayerEntity player, Vec3d spot, int count, int ticks, float radius) {
        Currents c = currents(player);
        if (c != null) {
            c.typhoon(spot, count, ticks, radius);
        }
    }

    public static void returnFrom(PlayerEntity player, Vec3d from, int count, int ticks) {
        Currents c = currents(player);
        if (c != null) {
            c.returnFrom(from, count, ticks);
        }
    }

    public static void thrown(PlayerEntity player) {
        Currents c = currents(player);
        if (c != null) {
            c.thrown();
        }
    }

    public static void parry(PlayerEntity player, Vec3d came) {
        Currents c = currents(player);
        if (c != null) {
            c.parry(Currents.sheet(came));
        }
    }

    public static void vortexHit(PlayerEntity player, Vec3d at) {
        Currents c = currents(player);
        if (c != null) {
            c.vortexHit(Currents.sheet(at));
        }
    }

    public static void needle(Vec3d from, Vec3d hit, Vec3d into) {
        double fly = HydroFxRender.TURN10 + from.distanceTo(hit) / HydroFxRender.V10;
        EntityHydroFx e = fx(EntityHydroFx.NEEDLE, hit, fly + 0.75);
        e.from = from;
        e.into = into;
        spawn(e);
    }

}
