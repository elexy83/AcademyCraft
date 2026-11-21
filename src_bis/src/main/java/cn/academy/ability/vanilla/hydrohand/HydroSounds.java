package cn.academy.ability.vanilla.hydrohand;

import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/**
 * The sounds of Hydro Hand: Minecraft's water sounds for now (original sounds may replace them later).
 */
public final class HydroSounds {

    private HydroSounds() {}

    public static final SoundEvent SUMMON = SoundEvents.ITEM_BUCKET_EMPTY;
    public static final SoundEvent DISMISS = SoundEvents.ITEM_BUCKET_FILL;
    public static final SoundEvent SPLASH = SoundEvents.ENTITY_GENERIC_SPLASH;
    public static final SoundEvent SPLASH_BIG = SoundEvents.ENTITY_PLAYER_SPLASH_HIGH_SPEED;
    public static final SoundEvent SWISH = SoundEvents.ENTITY_PLAYER_SWIM;
    public static final SoundEvent BUBBLES = SoundEvents.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE;
    public static final SoundEvent WHIRL = SoundEvents.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE;
    public static final SoundEvent WHIRL_FAR = SoundEvents.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_AMBIENT;
    public static final SoundEvent THROW = SoundEvents.ENTITY_SNOWBALL_THROW;
    public static final SoundEvent RAIN = SoundEvents.WEATHER_RAIN_ABOVE;

}
