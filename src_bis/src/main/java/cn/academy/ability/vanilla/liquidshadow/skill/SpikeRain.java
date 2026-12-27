package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.LiquidShadowData;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Spike Rain (Liquid Shadow, level 5): a press sends a capsule into the sky (10 at most, kept with the player).
 * Sneaking, the stored liquid falls back as a rain of spikes all around the player, in a radius growing with the
 * capsules (15 spikes each, over 2 seconds; under a roof they fall from it); the capsules are lost. Its sound (18/4B,
 * made as long as the rain on 2026-12-24) starts with the first spikes planted and ends with the last.
 */
public class SpikeRain extends Skill {

    public static final SpikeRain INSTANCE = new SpikeRain();

    private static final int RAIN_TICKS = 40, FALL_TICKS = 5, SPIKES_PER_CAPSULE = 15;

    private SpikeRain() {
        super("spike_rain", 5);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends LSContext.Press<SpikeRain> {

        /** Spikes falling: {x, y, z, ticks before the impact}. */
        private final List<double[]> falling = new ArrayList<>();
        private int spikesLeft, ticks;
        private double radius, ceiling;
        private float damage;
        private boolean raining;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            LiquidShadowData data = data();
            if (!player.isSneaking()) {
                if (data.sky >= LiquidShadowData.MAX_SKY) {
                    LSHelper.fail(player, "sky_full", LiquidShadowData.MAX_SKY);
                    return false;
                }
                if (!LSHelper.has(player, 1) || !consume(0, lerp(30, 20))) {
                    return false;
                }
                LSHelper.take(player, 1);
                data.setSky(data.sky + 1);
                Vec3d from = player.getPos().add(0, 1.4, 0);
                LSEffects.streak(player, from, from.add(0, 30, 0), 8);
                LSHelper.play(player, LSSounds.SKY, 1.0f, 1.0f);
                LSHelper.info(player, "sky_stored", data.sky, LiquidShadowData.MAX_SKY);
                ctx.addSkillExp(0.003f);
                return false;
            }
            int n = data.sky;
            if (n <= 0) {
                LSHelper.fail(player, "sky_empty");
                return false;
            }
            if (!consume(lerp(30, 20), lerp(100, 60))) {
                return false;
            }
            data.setSky(0);
            raining = true;
            spikesLeft = n * SPIKES_PER_CAPSULE;
            radius = 5 + 1.5 * n;
            float alloy = LSHelper.alloy(player);
            damage = lerp(6, 12) * (alloy < 0 ? 1 : 1 + MathUtils.lerpf(0.25f, 0.5f, alloy)); // Power
            // the spikes fall from 15 blocks above the player, or from the roof over him
            Vec3d eye = player.getEyePos();
            HitResult roof = player.getWorld().raycast(new RaycastContext(eye, eye.add(0, 15, 0),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
            ceiling = roof.getType() == HitResult.Type.MISS ? eye.y + 15 : Math.max(eye.y, roof.getPos().y - 0.6);
            ctx.setCooldown((int) lerp(120, 60));
            ctx.addSkillExp(0.01f);
            alloyExp();
            return true;
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void sr_tick() {
            if (!raining) {
                return;
            }
            ++ticks;
            if (ticks == FALL_TICKS) { // the first spikes plant now (made on tick 1, 4 ticks falling): their sound
                LSHelper.play(player, LSSounds.RAIN, 1.2f, 1.0f);
            }
            int ticksLeft = Math.max(1, RAIN_TICKS - ticks + 1);
            int now = (int) Math.ceil(spikesLeft / (double) ticksLeft);
            var rand = player.getRandom();
            for (int i = 0; i < now && spikesLeft > 0; ++i, --spikesLeft) {
                double a = rand.nextDouble() * Math.PI * 2, r = 1.5 + rand.nextDouble() * (radius - 1.5);
                Vec3d top = new Vec3d(player.getX() + Math.cos(a) * r, ceiling, player.getZ() + Math.sin(a) * r);
                HitResult hit = player.getWorld().raycast(new RaycastContext(top, top.add(0, -30, 0),
                        RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
                Vec3d ground = hit.getType() == HitResult.Type.MISS ? top.add(0, -15, 0) : hit.getPos();
                double fromY = Math.max(ground.y + 2, Math.min(ground.y + 14, ceiling));
                LSEffects.streak(player, new Vec3d(ground.x, fromY, ground.z), ground, FALL_TICKS);
                falling.add(new double[] { ground.x, ground.y, ground.z, FALL_TICKS });
            }
            for (Iterator<double[]> it = falling.iterator(); it.hasNext(); ) {
                double[] s = it.next();
                if (--s[3] > 0) {
                    continue;
                }
                it.remove();
                Box box = new Box(s[0] - 1.5, s[1] - 0.5, s[2] - 1.5, s[0] + 1.5, s[1] + 2.5, s[2] + 1.5);
                for (LivingEntity e : player.getWorld().getEntitiesByClass(LivingEntity.class, box,
                        e -> LSHelper.isFoe(player, e))) {
                    e.timeUntilRegen = 0;
                    ctx.attack(e, damage);
                }
            }
            if (spikesLeft <= 0 && falling.isEmpty()) {
                terminate();
            }
        }

    }

}
