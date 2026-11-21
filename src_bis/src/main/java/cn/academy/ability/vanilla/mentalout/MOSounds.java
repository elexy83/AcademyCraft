package cn.academy.ability.vanilla.mentalout;

import cn.academy.AcademyCraft;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;

/**
 * The sounds of Mental Out (assets/academy/sounds/mentalout, declared in sounds.json): original synthesized sounds on
 * Misaki's motifs (the remote's beep, star sparkles, mind waves). Not part of the original mod.
 */
public final class MOSounds {

    private MOSounds() {}

    /** The button of the remote: every cast. */
    public static final SoundEvent REMOTE = of("remote");
    /** The signal reaches a mind (every target hit). */
    public static final SoundEvent SIGNAL = of("signal");
    /** Star sparkle: a mind won over (follower, pet, discount, guard). */
    public static final SoundEvent KIRA = of("kira");
    public static final SoundEvent CRASH = of("crash");
    public static final SoundEvent EXTERIOR = of("exterior");
    public static final SoundEvent BERSERK = of("berserk");
    /** A mind resists (taming failed). */
    public static final SoundEvent RESIST = of("resist");
    /** A follower or a guard is released. */
    public static final SoundEvent RELEASE = of("release");

    /** Client side sounds of the incantation (played by name, see MentalOutClientContexts). */
    public static final String INCANT_LOOP = "mentalout.incant", READY = "mentalout.ready", CANCEL = "mentalout.cancel";

    private static SoundEvent of(String name) {
        return SoundEvent.of(AcademyCraft.id("mentalout." + name));
    }

    public static void register() {
        for (SoundEvent e : new SoundEvent[] { REMOTE, SIGNAL, KIRA, CRASH, EXTERIOR, BERSERK, RESIST, RELEASE,
                of("incant"), of("ready"), of("cancel") }) {
            Registry.register(Registries.SOUND_EVENT, e.getId(), e);
        }
    }

}
