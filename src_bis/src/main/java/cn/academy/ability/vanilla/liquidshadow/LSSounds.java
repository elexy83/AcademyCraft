package cn.academy.ability.vanilla.liquidshadow;

import cn.academy.AcademyCraft;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/**
 * The sounds of Liquid Shadow (assets/academy/sounds/liquidshadow, declared in sounds.json): made for the mod and chosen
 * by ear, moment by moment (src_bis/POWER_DESIGN.md § 7.5; tools/liquidshadow/ls_game_sounds.py puts them in). They
 * are played at pitch 1: as they were chosen. Not part of the original mod.
 */
public final class LSSounds {

    private LSSounds() {}

    /** 21D: a thin form takes shape (blade, pick, javelin). */
    public static final SoundEvent FORM = of("form");
    /** 19/2C: a tool melts back into the capsules (blade, pick, armour taken off, the hammer after its blow). */
    public static final SoundEvent MELT = of("put_away");
    /** 18/3B: a clone melts into a puddle. */
    public static final SoundEvent SPLASH = of("clone_death");
    /** 18/5A: a javelin or a disc thrown. */
    public static final SoundEvent THROW = of("throw");
    /** The javelin passing through a mob: Minecraft's trident hit, kept by the user for that moment. */
    public static final SoundEvent HIT = SoundEvents.ITEM_TRIDENT_HIT;
    /** 18/6C: the javelin sticks in a block. */
    public static final SoundEvent STICK = of("stick");
    /** 16B: the hammer's blow (6G by OtoLogic inside, CC BY 4.0, credited in the README). */
    public static final SoundEvent SLAM = of("slam");
    /** 15F: the hammer forms when the charge starts; its « tung » at 0.8 s, when it sets. */
    public static final SoundEvent CHARGE = of("charge");
    /** 18/10A: a thrown capsule comes back. */
    public static final SoundEvent RECOVER = of("recover");
    /** The clone's lash, from the side (17D) or over its head (17E), with a little of the 12A's liquid. */
    public static final SoundEvent WHIP_SIDE = of("whip_side"), WHIP_OVER = of("whip_over");
    /** 18/2C: the armour. */
    public static final SoundEvent ARMOR = of("armor");
    /** 18/8D: the disc bouncing from a foe to the next. */
    public static final SoundEvent RICOCHET = of("ricochet");
    /** 18/9C: the spikes fly up into the sky. */
    public static final SoundEvent SKY = of("sky");
    /** 18/4B: the spikes come down. */
    public static final SoundEvent RAIN = of("rain");
    /** 12B: the shadow going thin and liquid to slip out (a clone coming out of it). */
    public static final SoundEvent SLIP = of("slip");

    private static SoundEvent of(String name) {
        return SoundEvent.of(AcademyCraft.id("liquidshadow." + name));
    }

    public static void register() {
        for (SoundEvent e : new SoundEvent[] { FORM, MELT, SPLASH, THROW, STICK, SLAM, CHARGE, RECOVER, WHIP_SIDE,
                WHIP_OVER, ARMOR, RICOCHET, SKY, RAIN, SLIP }) {
            Registry.register(Registries.SOUND_EVENT, e.getId(), e);
        }
    }

}
