package cn.academy.client.sound;

import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * A stoppable&repeatable sound that follows an entity (client only).
 * @author WeAthFolD
 */
public class FollowEntitySound extends MovingSoundInstance {

    public final Entity entity;

    public FollowEntitySound(Entity _entity, String name, SoundCategory category) {
        super(SoundEvent.of(Identifier.of("academy", name)), category, SoundInstance.createRandom());
        entity = _entity;

        tick();
    }

    public FollowEntitySound setVolume(float volume) {
        this.volume = volume;
        return this;
    }

    public FollowEntitySound setLoop() {
        this.repeat = true;
        return this;
    }

    public void stop() {
        this.setDone();
    }

    /** MovingSound#update of 1.12 (the position was stored as floats). */
    @Override
    public void tick() {
        this.x = (float) entity.getX();
        this.y = (float) entity.getY();
        this.z = (float) entity.getZ();
    }

}
