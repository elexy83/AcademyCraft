package cn.academy.client.sound;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Generic sound playing utils (client only).
 * @author WeAthFolD
 */
public class ACSounds {

    public static void playClient(Entity target, String name, SoundCategory category, float volume) {
        playClient(new FollowEntitySound(target, name, category).setVolume(volume));
    }

    public static void playClient(World world, double x, double y, double z, String name, SoundCategory category, float vol, float pitch) {
        world.playSound(x, y, z,
            SoundEvent.of(Identifier.of("academy", name)),
            category,
            vol, pitch, false
        );
    }

    public static void playClient(SoundInstance sound) {
        MinecraftClient.getInstance().getSoundManager().play(sound);
    }

}
