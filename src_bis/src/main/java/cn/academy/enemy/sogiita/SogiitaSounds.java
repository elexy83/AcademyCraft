package cn.academy.enemy.sogiita;

import cn.academy.AcademyCraft;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;

/**
 * The sounds of Sogiita Gunha (assets/academy/sounds/sogiita, declared in sounds.json): made for the mod, chosen by ear moment by
 * moment (SOGIITA_GUNHA.md, « Refonte », R.7; tools/sogiita/sound_game.py puts them in). How loud each one is, is in its file: the
 * volume it is played at only says how far it is heard (16 blocks each).
 */
public final class SogiitaSounds {

    private SogiitaSounds() {}

    /** 1A: the brush, while he draws his fist back: it warns of the blow. */
    public static final SoundEvent BRUSH = of("brush");
    /** 2A: his blow lands; his fist meets nothing: the same smoke, without the blow. */
    public static final SoundEvent BLOW = of("blow"), MISS = of("miss");
    /** 3B: he strikes the ground: the earth bursts and falls back. */
    public static final SoundEvent GROUND = of("ground");
    /** 4A, in two since he isn't at the same place: he goes, he is there. */
    public static final SoundEvent VANISH = of("vanish"), PUFF = of("puff");
    /** He takes off with a puff; he runs at someone. */
    public static final SoundEvent JUMP = of("jump"), RUSH = of("rush");
    /** 5A: his charge, from his foot on the ground to the blow, for each length it has. */
    private static final SoundEvent CHARGE_30 = of("charge_30"), CHARGE_24 = of("charge_24"), CHARGE_20 = of("charge_20");
    /** 6B: the Super Sugoi Punch. */
    public static final SoundEvent SUPER = of("super");
    /** 7B: the five columns of his second breath. */
    public static final SoundEvent WALL = of("wall");
    /** Five small clouds over his new friend. */
    public static final SoundEvent FIVE = of("five");

    /** Of a charge of so many ticks. */
    public static SoundEvent charge(int ticks) {
        return ticks > 27 ? CHARGE_30 : ticks > 22 ? CHARGE_24 : CHARGE_20;
    }

    private static SoundEvent of(String name) {
        return SoundEvent.of(AcademyCraft.id("sogiita." + name));
    }

    static void register() {
        for (SoundEvent e : new SoundEvent[] { BRUSH, BLOW, MISS, GROUND, VANISH, PUFF, JUMP, RUSH, CHARGE_30, CHARGE_24, CHARGE_20, SUPER,
                WALL, FIVE }) {
            Registry.register(Registries.SOUND_EVENT, e.getId(), e);
        }
    }

}
