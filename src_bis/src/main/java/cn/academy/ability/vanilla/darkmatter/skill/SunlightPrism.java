package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.darkmatter.DarkMatterHelper;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * Sunlight Prism (Dark Matter, level 4): only by day under the sky. While the key is held, the wings spread and send
 * the sunlight back in a large cone in front of the player, which burns what it lights.
 */
public class SunlightPrism extends Skill {

    public static final SunlightPrism INSTANCE = new SunlightPrism();

    /** Half angle of the cone (degrees), also used by the rendering. */
    public static final double HALF_ANGLE = 22;
    private static final int HIT_INTERVAL = 10;
    /** The cone of light fires 0.38 s after the halo (WingsRender, POWER_DESIGN.md § 10.6 8B). */
    private static final double FIRE_TICKS = 7.6;

    private SunlightPrism() {
        super("sunlight_prism", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    /** Whether the sun shines on the player. */
    public static boolean sunOn(PlayerEntity player) {
        World world = player.getWorld();
        return world.isDay() && world.isSkyVisible(BlockPos.ofFloored(player.getEyePos()));
    }

    public static class Ctx extends DMContext.Hold<SunlightPrism> {

        private final Map<Integer, Integer> lastHit = new HashMap<>();
        private boolean started;
        private int ticks;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
        private void sp_start() {
            if (!DarkMatterHelper.checkWings(player)) {
                terminate();
                return;
            }
            if (!sunOn(player)) {
                DarkMatterHelper.fail(player, "no_sun");
                terminate();
                return;
            }
            if (!consume(lerp(40, 25), 0)) {
                terminate();
                return;
            }
            started = true;
            data().setPrism(true);
            DarkMatterHelper.play(player, DMSounds.PRISM_ON, 1.0f, 1.3f);
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void sp_tick() {
            if (!started) {
                return;
            }
            if (!data().wings || !sunOn(player) || !consume(0, lerp(1.5f, 0.9f))) {
                terminate();
                return;
            }
            if (ticks++ % 40 == 0) {
                DarkMatterHelper.play(player, DMSounds.PRISM, 1.0f, 1.5f);
            }
            float damage = lerp(2, 5), range = lerp(10, 18);
            int fire = (int) lerp(2, 6);
            for (LivingEntity e : DarkMatterHelper.inCone(player, range, HALF_ANGLE)) {
                Integer last = lastHit.get(e.getId());
                if (last != null && ticks - last < HIT_INTERVAL) {
                    continue;
                }
                // not before the cone of light gets to it: it fires 0.38 s after the halo, reaches its end in 0.12 s
                // (POWER_DESIGN.md § 10.7)
                if (ticks < FIRE_TICKS + 2.4 * e.distanceTo(player) / range) {
                    continue;
                }
                lastHit.put(e.getId(), ticks);
                // VecManip's Vector Reflection sends the light back (even with Unknown Matter): no fire on him
                if (DarkMatterHelper.attack(ctx, e, damage)) {
                    e.setOnFireFor(fire);
                }
                DMEffects.prismHit(player, e);
                ctx.addSkillExp(0.002f);
            }
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void sp_end() {
            if (started) {
                data().setPrism(false);
                ctx.setCooldown((int) lerp(40, 20));
            }
        }

    }

}
