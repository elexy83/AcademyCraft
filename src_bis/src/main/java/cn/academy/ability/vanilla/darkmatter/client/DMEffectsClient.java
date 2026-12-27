package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.entity.EntityDMFx;
import cn.academy.ability.vanilla.darkmatter.entity.EntityWings;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client side of DMEffects (client only): spawns the effect entities and starts the wing animations. Their lives are
 * those of the approved clips (POWER_DESIGN.md § 10.6, drawn by DMFxRender).
 */
public final class DMEffectsClient {

    private DMEffectsClient() {}

    private static int seeds;

    private static EntityDMFx fx(int kind, Vec3d at, int life) {
        World world = MinecraftClient.getInstance().world;
        EntityDMFx e = new EntityDMFx(world, kind);
        e.setPosition(at);
        e.at = at;
        e.life = life;
        e.seed = ++seeds * 7919;
        return e;
    }

    private static void spawn(EntityDMFx e) {
        if (e.getWorld() != null) {
            e.getWorld().spawnEntity(e);
        }
    }

    private static EntityDMFx fromPlayer(int kind, PlayerEntity player, int life) {
        EntityDMFx e = fx(kind, player.getPos().add(0, 1.3, 0), life);
        e.player = player;
        e.look = player.getRotationVec(1);
        e.yaw = player.getYaw();
        return e;
    }

    public static void wingAction(PlayerEntity player, int action) {
        EntityWings wings = DMClient.wingsOf(player);
        if (wings == null) {
            return; // the deployment is played when the wings appear (DMClient)
        }
        if (action == DMEffects.ACTION_DEPLOY && wings.action == action && GameTimer.getTime() - wings.actionStart < 0.3) {
            return; // already playing (started when the wings appeared)
        }
        wings.startAction(action);
    }

    /** The bright line of Wing Strike's cut across what the blade hits (2B: 0.4 s, it moves with it). */
    public static void cut(PlayerEntity player, Entity target) {
        EntityDMFx e = fx(EntityDMFx.CUT, target.getPos(), 8);
        e.player = player;
        e.look = player.getRotationVec(1);
        e.target = target;
        spawn(e);
    }

    /** Glittering Gale's gust (3B), from 0.75 blocks ahead of the chest along the look; gone in 1.35 s. */
    public static void gale(PlayerEntity player, float range) {
        EntityDMFx e = fromPlayer(EntityDMFx.GALE, player, 27);
        float yaw = player.getYaw() * 0.017453292f;
        e.at = player.getPos().add(-Math.sin(yaw) * 0.75, 1.3, Math.cos(yaw) * 0.75);
        e.size = range;
        spawn(e);
    }

    /** Wing Lance: the main wings themselves stretch to the point (WingsRender). */
    public static void lance(PlayerEntity player, Vec3d to) {
        EntityWings wings = DMClient.wingsOf(player);
        if (wings != null) {
            wings.lanceTo = to;
            if (wings.action != DMEffects.ACTION_LANCE || GameTimer.getTime() - wings.actionStart > 0.2) {
                wings.action = DMEffects.ACTION_LANCE;
                wings.actionStart = GameTimer.getTime();
            }
        }
    }

    /** Wing Lance goes through something: a puff of flakes and a flash (5A). */
    public static void lanceHit(PlayerEntity player, Vec3d at) {
        EntityDMFx e = fx(EntityDMFx.LANCE_HIT, at, 20);
        e.player = player;
        spawn(e);
    }

    /** Sunlight Prism's light on what it hits (8B), until its next hit. */
    public static void prismHit(PlayerEntity player, Entity target) {
        EntityDMFx e = fx(EntityDMFx.PRISM_HIT, target.getPos(), 11);
        e.player = player;
        e.target = target;
        spawn(e);
    }

    /** Matter Sphere's burst (6D): the spray of flakes and the loose feathers fall for 2 s. */
    public static void explosion(Vec3d at, float radius) {
        EntityDMFx e = fx(EntityDMFx.EXPLOSION, at, 40);
        e.size = radius;
        spawn(e);
    }

    public static void sparkle(Vec3d at, float size) {
        EntityDMFx e = fx(EntityDMFx.SPARKLE, at, 12);
        e.size = size;
        spawn(e);
    }

    public static void converge(Vec3d at) {
        spawn(fx(EntityDMFx.CONVERGE, at, 20));
    }

}
