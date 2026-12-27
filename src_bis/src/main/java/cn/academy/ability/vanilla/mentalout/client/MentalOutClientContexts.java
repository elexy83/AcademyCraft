package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.Context;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.skill.*;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.sound.SoundCategory;

/**
 * Client side of the Mental Out contexts (client only): the hand that points and presses the remote, the button of
 * the skill clicked on the 3D remote and the arm's gesture (RemoteState, RemotePose: every player around sees them),
 * and for the incantations the star round the crosshair (MOIncantationHUD, 9B), its sounds and the held remote; no
 * particles (POWER_DESIGN.md § 11: only the target shows the power).
 */
public final class MentalOutClientContexts {

    private MentalOutClientContexts() {}

    @SuppressWarnings("unchecked")
    public static Class<? extends ClientContext>[] all() {
        return new Class[] { MemoryWipeC.class, MindLeashC.class, AffectionImplantC.class, MindScrambleC.class,
                MentalCrashC.class, QueensGuardC.class, CommonEnemyC.class, BerserkModeC.class, ExteriorC.class };
    }

    /** Instant skills: the remote is pointed and its button pressed when the key goes down. */
    public static class Press extends ClientContext {

        private final String button;

        public Press(Context parent, String button) {
            super(parent);
            this.button = button;
        }

        @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
        private void mo_press() {
            if (isLocal() && MentalOutHelper.holdsRemote(player)) {
                if (MentalOutHelper.remoteInHand(player)) {
                    RemoteHand.press(player);
                }
                RemoteState.press(player, button);
            }
        }

        /** The other players around see the button clicked when the skill comes alive on their client. */
        @Listener(channel = MSG_MADEALIVE, side = Side.CLIENT)
        private void mo_seen() {
            if (!isLocal() && MentalOutHelper.holdsRemote(player)) {
                RemoteState.press(player, button);
            }
        }
    }

    /** Incantations. */
    public static class Incant extends ClientContext {

        private final IncantationContext<?> incantation;
        private final String button;
        private MOIncantationHUD hud;
        private RemoteHand hand;
        private FollowEntitySound loop;
        private int ticks;
        private boolean readyShown, ended;

        public Incant(Context parent, String button) {
            super(parent);
            incantation = (IncantationContext<?>) parent;
            this.button = button;
        }

        private float progress() {
            if (isLocal()) {
                return Math.min(1, (float) incantation.getTicks() / incantation.getIncantTicks());
            }
            return Math.min(1, (float) ticks / incantation.getIncantTicks());
        }

        /** The local incantation's progress between two ticks (the star round the crosshair fills smoothly). */
        private double progress(double tickDelta) {
            if (!incantation.isIncanting()) {
                return progress();
            }
            return Math.min(1, (incantation.getTicks() + tickDelta) / incantation.getIncantTicks());
        }

        @Listener(channel = MSG_KEYDOWN, side = Side.CLIENT)
        private void mo_start() {
            if (isLocal() && MentalOutHelper.holdsRemote(player)) {
                hud = MOIncantationHUD.start(this::progress);
                if (MentalOutHelper.remoteInHand(player)) {
                    hand = RemoteHand.hold(player);
                }
                RemoteState.hold(player, button);
            }
        }

        /** The other players around see the button held glowing. */
        @Listener(channel = MSG_MADEALIVE, side = Side.CLIENT)
        private void mo_seen() {
            if (!isLocal() && MentalOutHelper.holdsRemote(player)) {
                RemoteState.hold(player, button);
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
            if (p >= 1 && !readyShown) {
                readyShown = true;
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
            RemoteState.release(player, cast);
        }
    }

    @RegClientContext(MemoryWipe.Ctx.class)
    public static class MemoryWipeC extends Press {
        public MemoryWipeC(MemoryWipe.Ctx parent) {
            super(parent, "b1");
        }
    }

    @RegClientContext(MindLeash.Ctx.class)
    public static class MindLeashC extends Press {
        public MindLeashC(MindLeash.Ctx parent) {
            super(parent, "b2");
        }
    }

    @RegClientContext(AffectionImplant.Ctx.class)
    public static class AffectionImplantC extends Press {
        public AffectionImplantC(AffectionImplant.Ctx parent) {
            super(parent, "b3");
        }
    }

    @RegClientContext(MindScramble.Ctx.class)
    public static class MindScrambleC extends Press {
        public MindScrambleC(MindScramble.Ctx parent) {
            super(parent, "b4");
        }
    }

    @RegClientContext(MentalCrash.Ctx.class)
    public static class MentalCrashC extends Press {
        public MentalCrashC(MentalCrash.Ctx parent) {
            super(parent, "b6");
        }
    }

    @RegClientContext(QueensGuard.Ctx.class)
    public static class QueensGuardC extends Press {
        public QueensGuardC(QueensGuard.Ctx parent) {
            super(parent, "b8");
        }
    }

    @RegClientContext(CommonEnemy.Ctx.class)
    public static class CommonEnemyC extends Incant {
        public CommonEnemyC(CommonEnemy.Ctx parent) {
            super(parent, "b5");
        }
    }

    @RegClientContext(BerserkMode.Ctx.class)
    public static class BerserkModeC extends Incant {
        public BerserkModeC(BerserkMode.Ctx parent) {
            super(parent, "b7");
        }
    }

    @RegClientContext(Exterior.Ctx.class)
    public static class ExteriorC extends Incant {
        public ExteriorC(Exterior.Ctx parent) {
            super(parent, RemoteState.EXTERIOR);
        }
    }

}
