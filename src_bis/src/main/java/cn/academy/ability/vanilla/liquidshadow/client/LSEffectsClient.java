package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.ability.vanilla.liquidshadow.entity.EntityLSAttach;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLSFx;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client side of LSEffects (client only): spawns the effect entities.
 */
public final class LSEffectsClient {

    private LSEffectsClient() {}

    private static int seeds;

    private static EntityLSFx fx(int kind, Vec3d at, int life) {
        World world = MinecraftClient.getInstance().world;
        EntityLSFx e = new EntityLSFx(world, kind);
        e.setPosition(at);
        e.from = at;
        e.life = life;
        e.seed = ++seeds * 7919;
        return e;
    }

    private static void spawn(EntityLSFx e) {
        if (e.getWorld() != null) {
            e.getWorld().spawnEntity(e);
        }
    }

    public static void splash(Vec3d at, float size) {
        EntityLSFx e = fx(EntityLSFx.SPLASH, at, 12);
        e.size = size;
        spawn(e);
    }

    public static void travel(Vec3d from, Entity to) {
        EntityLSFx e = fx(EntityLSFx.TRAVEL, from, 10);
        e.target = to;
        e.to = to.getPos().add(0, to.getHeight() * 0.6, 0);
        spawn(e);
    }

    /** A clone's attack begins: CloneRender plays it (CloneMoves), facing yaw. */
    public static void cloneAttack(Entity clone, Entity target, int kind, float yaw) {
        if (clone instanceof EntityLiquidClone c) {
            c.attackAt = GameTimer.getTime();
            c.attackKind = kind;
            c.attackTarget = target;
            c.attackYaw = yaw;
        }
    }

    /** The hammer of a clone smashing the ground: its crown, its wave; the view shakes nearby (80 % of the player's). */
    public static void cloneSlam(Vec3d at, float radius) {
        EntityLSFx e = fx(EntityLSFx.RING, at, 12);
        e.size = radius;
        spawn(e);
        PlayerEntity me = MinecraftClient.getInstance().player;
        if (me != null && me.squaredDistanceTo(at) < 10 * 10) {
            LSClient.shake(0.8);
        }
    }

    /** White streaks bursting out of a blow (LSFxRender#burst: Flash), for 0.1 s. */
    public static void burst(Vec3d at, int count, float rIn, float rOut, float width) {
        EntityLSFx e = fx(EntityLSFx.BURST, at, 3);
        e.flight = count;
        e.size = rIn;
        e.reach = rOut;
        e.width = width;
        spawn(e);
    }

    /** A clone melted (its death): the puddle it leaves, after its death animation. */
    public static void melt(Vec3d at) {
        spawn(fx(EntityLSFx.PUDDLE, at, 70));
    }

    /** The hammer swung down: its head goes where the skill will strike (LiquidHammer#ground). */
    public static void swing(PlayerEntity player) {
        EntityLSAttach attach = LSClient.attachOf(player);
        if (attach != null) {
            Vec3d at = cn.academy.ability.vanilla.liquidshadow.skill.LiquidHammer.ground(player);
            HammerAnim.swing(attach, GameTimer.getTime(), at.y - player.getY());
        }
    }

    public static void slam(PlayerEntity player, Vec3d at, float radius) {
        EntityLSAttach attach = LSClient.attachOf(player);
        if (attach != null) {
            attach.slamAt = GameTimer.getTime();
        }
        if (player == MinecraftClient.getInstance().player) {
            LSClient.shake(1);
        }
        EntityLSFx e = fx(EntityLSFx.RING, at, 12);
        e.size = radius;
        spawn(e);
    }

    public static void streak(Vec3d from, Vec3d to, int ticks) {
        // to the sky: the jet; down: a needle, planted a moment then melting (LSFxRender#streak)
        EntityLSFx e = fx(EntityLSFx.STREAK, to, to.y > from.y ? ticks + 4 : ticks + 42);
        e.flight = ticks;
        e.from = from;
        e.to = to;
        spawn(e);
    }

}
