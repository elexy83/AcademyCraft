package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Hydro Sphere (Hydro Hand, level 2): hold the key, every available serpent merges into a sphere in front of the
 * player; release it to throw it. The damage grows with the serpents; afterwards they come back, but one is lost.
 * Released too early, nothing happens (the serpents go back, nothing is spent).
 */
public class HydroSphere extends Skill {

    public static final HydroSphere INSTANCE = new HydroSphere();

    /** Ticks to form the sphere; holding longer than MAX_HOLD cancels it. */
    public static final int FORM_TICKS = 12, MAX_HOLD = 200;

    private HydroSphere() {
        super("hydro_sphere", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends HydroContext<HydroSphere> {

        private int serpents, ticks;
        private boolean thrown;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
        private void hs_start() {
            if (!HydroHelper.checkSerpents(player, 1)) {
                terminate();
                return;
            }
            int n = data().available();
            if (reserve(n)) {
                serpents = n;
                data().setSphere(n);
                HydroHelper.play(player, HydroSounds.BUBBLES, 0.8f, 1.1f);
            } else {
                terminate();
            }
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void hs_tick() {
            if (serpents == 0) {
                return;
            }
            if (!serpentsAlive()) {
                serpents = 0; // dismissed or fallen apart meanwhile
                terminate();
            } else if (++ticks > MAX_HOLD) {
                terminate();
            }
        }

        @Listener(channel = MSG_KEYUP, side = Side.CLIENT)
        private void hs_keyUp() {
            sendToServer(MSG_PERFORM);
        }

        @Listener(channel = MSG_KEYABORT, side = Side.CLIENT)
        private void hs_keyAbort() {
            terminate();
        }

        @Listener(channel = MSG_PERFORM, side = Side.SERVER)
        private void hs_throw() {
            try {
                if (serpents > 0 && ticks >= FORM_TICKS && serpentsAlive() &&
                        consume(lerp(40, 25), lerp(140, 90) + lerp(20, 12) * serpents)) {
                    EntityHydroSphere sphere = new EntityHydroSphere(player.getWorld(), player, serpents, gen,
                            lerp(5, 8) * serpents, lerp(2, 3.5f));
                    player.getWorld().spawnEntity(sphere);
                    thrown = true;
                    HydroEffects.thrown(player);    // before the flag: the currents in the ball fly with it
                    data().setSphere(0);
                    HydroHelper.play(player, HydroSounds.THROW, 1.0f, 0.6f);
                    HydroHelper.play(player, HydroSounds.SWISH, 0.8f, 0.9f);
                    ctx.setCooldown((int) lerp(60, 30));
                    ctx.addSkillExp(0.004f * serpents);
                }
            } finally {
                terminate();
            }
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void hs_end() {
            if (serpents > 0 && !thrown && serpentsAlive()) {
                HydroData data = data();
                data.setSphere(0);
                data.release(serpents, gen);
            }
        }

    }

}
