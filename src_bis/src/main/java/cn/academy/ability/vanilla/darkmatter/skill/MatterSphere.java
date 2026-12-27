package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.darkmatter.DarkMatterHelper;
import cn.academy.ability.vanilla.darkmatter.entity.EntityMatterSphere;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Matter Sphere (Dark Matter, level 3): hold the key, a white sphere of unknown matter forms in front of the player;
 * release it to throw it: it explodes strongly where it lands. Released too early, nothing is spent.
 */
public class MatterSphere extends Skill {

    public static final MatterSphere INSTANCE = new MatterSphere();

    /** Ticks to form the sphere; holding longer than MAX_HOLD cancels it. */
    public static final int FORM_TICKS = 16, MAX_HOLD = 200;

    private MatterSphere() {
        super("matter_sphere", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends DMContext<MatterSphere> {

        private boolean started, thrown;
        private int ticks;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
        private void ms_start() {
            if (!DarkMatterHelper.checkWings(player)) {
                terminate();
                return;
            }
            started = true;
            data().setSphere(true);
            DarkMatterHelper.play(player, DMSounds.CHARGE, 0.8f, 1.4f);
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void ms_tick() {
            if (!started) {
                return;
            }
            if (!data().wings || ++ticks > MAX_HOLD) {
                terminate();
            }
        }

        @Listener(channel = MSG_KEYUP, side = Side.CLIENT)
        private void ms_keyUp() {
            sendToServer(MSG_PERFORM);
        }

        @Listener(channel = MSG_KEYABORT, side = Side.CLIENT)
        private void ms_keyAbort() {
            terminate();
        }

        @Listener(channel = MSG_PERFORM, side = Side.SERVER)
        private void ms_throw() {
            try {
                if (started && ticks >= FORM_TICKS && data().wings && consume(lerp(60, 40), lerp(260, 180))) {
                    boolean breakBlocks = ctx.canBreakBlock(player.getWorld());
                    player.getWorld().spawnEntity(new EntityMatterSphere(player.getWorld(), player, lerp(12, 24),
                            lerp(3, 5), breakBlocks ? lerp(2.5f, 4) : 0));
                    thrown = true;
                    DarkMatterHelper.play(player, DMSounds.FLAP, 1.0f, 0.8f);
                    DarkMatterHelper.play(player, DMSounds.SHOOT, 0.8f, 0.6f);
                    ctx.setCooldown((int) lerp(120, 60));
                    ctx.addSkillExp(0.01f);
                }
            } finally {
                terminate();
            }
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void ms_end() {
            if (started) {
                data().setSphere(false);
            }
        }

    }

}
