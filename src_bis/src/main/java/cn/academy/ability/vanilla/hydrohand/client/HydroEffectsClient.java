package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.entity.EntityHydroFx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client side of HydroEffects (client only): spawns the effect entities.
 */
public final class HydroEffectsClient {

    private HydroEffectsClient() {}

    private static int seeds;

    private static EntityHydroFx fx(int kind, Vec3d at, int life) {
        World world = MinecraftClient.getInstance().world;
        EntityHydroFx e = new EntityHydroFx(world, kind);
        e.setPosition(at);
        e.life = life;
        e.seed = ++seeds * 7919;
        return e;
    }

    private static void spawn(EntityHydroFx e) {
        if (e.getWorld() != null) {
            e.getWorld().spawnEntity(e);
        }
    }

    public static void summon(PlayerEntity player) {
        EntityHydroFx e = fx(EntityHydroFx.BURST, player.getPos(), 16);
        e.player = player;
        spawn(e);
    }

    public static void dismiss(PlayerEntity player) {
        EntityHydroFx e = fx(EntityHydroFx.BURST, player.getPos(), 14);
        e.player = player;
        e.back = true;
        spawn(e);
    }

    public static void collapse(PlayerEntity player) {
        EntityHydroFx e = fx(EntityHydroFx.FALL, player.getPos(), 22);
        e.from = player.getPos();
        spawn(e);
    }

    public static void strike(PlayerEntity player, Entity target, int outTicks, int delay) {
        EntityHydroFx e = fx(EntityHydroFx.STRIKE, player.getPos(), outTicks * 2);
        e.player = player;
        e.target = target;
        e.to = target.getPos().add(0, target.getHeight() * 0.6, 0);
        e.delay = delay;
        spawn(e);
    }

    public static void splash(Vec3d at, float radius) {
        EntityHydroFx e = fx(EntityHydroFx.SPLASH, at, 14);
        e.to = at;
        e.size = radius;
        spawn(e);
    }

    public static void travel(PlayerEntity player, Vec3d point, int count, int ticks, boolean back) {
        EntityHydroFx e = fx(EntityHydroFx.TRAVEL, point, ticks);
        e.player = player;
        e.from = player.getPos().add(0, 1.3, 0);
        e.to = point;
        e.count = count;
        e.back = back;
        spawn(e);
    }

    public static void drop(Vec3d from, Vec3d to, int ticks) {
        EntityHydroFx e = fx(EntityHydroFx.DROP, to, ticks + 6);
        e.from = from;
        e.to = to;
        spawn(e);
    }

}
