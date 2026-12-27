package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.ctrl.KeyDelegates;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

import java.util.HashMap;
import java.util.Map;

/**
 * Serpent Vortex (Hydro Hand, level 3): toggled by the key, 3 serpents spin very fast around the player and hurt what
 * they touch. It costs CP over time (an upkeep, like Aqua Armor) and stops when the CP runs out.
 */
public class SerpentVortex extends Skill {

    public static final SerpentVortex INSTANCE = new SerpentVortex();

    /** Horizontal reach of the spinning serpents, and the ticks between two hits on the same entity. */
    public static final double REACH = 3.2;
    private static final int HIT_INTERVAL = 10;

    private SerpentVortex() {
        super("serpent_vortex", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        rt.addKey(keyid, KeyDelegates.contextActivate(this, Ctx.class, Ctx::new));
    }

    public static class Ctx extends HydroContext<SerpentVortex> {

        private final Map<Integer, Integer> lastHit = new HashMap<>();
        private int ticks;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
        private void sv_start() {
            if (!HydroHelper.checkSerpents(player, 3) || !consume(lerp(35, 22), 0) || !reserve(3)) {
                terminate();
                return;
            }
            data().setVortex(true);
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void sv_tick() {
            if (gen < 0) {
                return;
            }
            if (!serpentsAlive() || !ctx.cpData.isActivated()) {
                terminate();
                return;
            }
            if (!ctx.cpData.consumeUpkeep(lerp(24, 14) / 20)) {
                HydroHelper.fail(player, "vortex_no_cp");
                terminate();
                return;
            }
            if (ticks++ % 30 == 0) {
                HydroHelper.play(player, HydroSounds.WHIRL, 0.9f, 1.3f);
            }
            Box box = player.getBoundingBox().expand(REACH, 1.5, REACH);
            float damage = lerp(3, 7);
            for (Entity e : player.getWorld().getOtherEntities(player, box,
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
                double dx = e.getX() - player.getX(), dz = e.getZ() - player.getZ();
                if (dx * dx + dz * dz > REACH * REACH) {
                    continue;
                }
                Integer last = lastHit.get(e.getId());
                if (last != null && ticks - last < HIT_INTERVAL) {
                    continue;
                }
                lastHit.put(e.getId(), ticks);
                ctx.attack(e, damage);
                HydroHelper.knockback(e, player.getX(), player.getZ(), 0.5, 0.2);
                HydroEffects.vortexHit(player, e.getPos().add(0, e.getHeight() * 0.5, 0));
                ctx.addSkillExp(0.002f);
            }
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void sv_end() {
            if (gen < 0) {
                return;
            }
            if (serpentsAlive()) {
                HydroData data = data();
                data.setVortex(false);
                data.release(3, gen);
            }
            ctx.setCooldown((int) lerp(40, 20));
        }

    }

}
