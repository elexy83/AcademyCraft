package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.Context;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.skill.*;
import cn.lambdalib2.auxgui.AuxGuiHandler;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.sound.SoundCategory;

/**
 * Client side of the Mental Out contexts (client only): the hand that points and presses the remote, and for the
 * incantations the HUD, the spiralling particles (seen by every player around) and the held remote.
 */
public final class MentalOutClientContexts {

    private MentalOutClientContexts() {}

    @SuppressWarnings("unchecked")
    public static Class<? extends ClientContext>[] all() {
        return new Class[] { MemoryWipeC.class, MindLeashC.class, AffectionImplantC.class, MindScrambleC.class,
                MentalCrashC.class, QueensGuardC.class, CommonEnemyC.class, BerserkModeC.class, ExteriorC.class };
    }

    /** Instant skills: the remote is pointed and pressed when the key goes down. */
    public static class Press extends ClientContext {

        public Press(Context parent) {
            super(parent);
        }

        @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
        private void mo_press() {
            if (isLocal() && MentalOutHelper.holdsRemote(player)) {
                RemoteHand.press(player);
            }
        }
    }

    /** Incantations. */
    public static class Incant extends ClientContext {

        private final IncantationContext<?> incantation;
        private MOIncantationHUD hud;
        private RemoteHand hand;
        private FollowEntitySound loop;
        private int ticks;
        private boolean readyShown, ended;

        public Incant(Context parent) {
            super(parent);
            incantation = (IncantationContext<?>) parent;
        }

        private float progress() {
            if (isLocal()) {
                return Math.min(1, (float) incantation.getTicks() / incantation.getIncantTicks());
            }
            return Math.min(1, (float) ticks / incantation.getIncantTicks());
        }

        @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
        private void mo_start() {
            if (isLocal() && MentalOutHelper.holdsRemote(player)) {
                hud = new MOIncantationHUD(this::progress);
                AuxGuiHandler.register(hud);
                hand = RemoteHand.hold(player);
            }
        }

        @Listener(channel = MSG_TICK, side = Side.CLIENT)
        private void mo_tick() {
            if (ended || (isLocal() && !incantation.isIncanting())) {
                return;
            }
            ++ticks;
            if (loop == null) {
                loop = new FollowEntitySound(player, MOSounds.INCANT_LOOP, SoundCategory.PLAYERS).setLoop().setVolume(0.7f);
                ACSounds.playClient(loop);
            }
            float p = progress();
            MOEffectsClient.incant(player, ticks, p, MOEffects.GOLD);
            if (p >= 1 && !readyShown) {
                readyShown = true;
                MOEffectsClient.ready(player, MOEffects.GOLD);
                ACSounds.playClient(player, MOSounds.READY, SoundCategory.PLAYERS, 0.9f);
            }
        }

        @Listener(channel = IncantationContext.MSG_CAST, side = Side.CLIENT)
        private void mo_cast() {
            end(true);
        }

        @Listener(channel = MSG_TERMINATED, side = Side.CLIENT)
        private void mo_terminated() {
            end(false);
        }

        private void end(boolean cast) {
            if (ended) {
                return;
            }
            ended = true;
            if (loop != null) {
                loop.stop();
            }
            if (!cast && ticks > 0) {
                ACSounds.playClient(player, MOSounds.CANCEL, SoundCategory.PLAYERS, 0.7f);
            }
            if (hud != null) {
                hud.end(cast);
            }
            if (hand != null) {
                hand.release(cast);
            }
        }
    }

    @RegClientContext(MemoryWipe.Ctx.class)
    public static class MemoryWipeC extends Press {
        public MemoryWipeC(MemoryWipe.Ctx parent) {
            super(parent);
        }
    }

    @RegClientContext(MindLeash.Ctx.class)
    public static class MindLeashC extends Press {
        public MindLeashC(MindLeash.Ctx parent) {
            super(parent);
        }
    }

    @RegClientContext(AffectionImplant.Ctx.class)
    public static class AffectionImplantC extends Press {
        public AffectionImplantC(AffectionImplant.Ctx parent) {
            super(parent);
        }
    }

    @RegClientContext(MindScramble.Ctx.class)
    public static class MindScrambleC extends Press {
        public MindScrambleC(MindScramble.Ctx parent) {
            super(parent);
        }
    }

    @RegClientContext(MentalCrash.Ctx.class)
    public static class MentalCrashC extends Press {
        public MentalCrashC(MentalCrash.Ctx parent) {
            super(parent);
        }
    }

    @RegClientContext(QueensGuard.Ctx.class)
    public static class QueensGuardC extends Press {
        public QueensGuardC(QueensGuard.Ctx parent) {
            super(parent);
        }
    }

    @RegClientContext(CommonEnemy.Ctx.class)
    public static class CommonEnemyC extends Incant {
        public CommonEnemyC(CommonEnemy.Ctx parent) {
            super(parent);
        }
    }

    @RegClientContext(BerserkMode.Ctx.class)
    public static class BerserkModeC extends Incant {
        public BerserkModeC(BerserkMode.Ctx parent) {
            super(parent);
        }
    }

    @RegClientContext(Exterior.Ctx.class)
    public static class ExteriorC extends Incant {
        public ExteriorC(Exterior.Ctx parent) {
            super(parent);
        }
    }

}
