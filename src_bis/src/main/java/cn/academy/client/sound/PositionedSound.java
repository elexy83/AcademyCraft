package cn.academy.client.sound;

import cn.academy.Resources;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;

/**
 * @author WeAthFolD
 */
public class PositionedSound extends MovingSoundInstance {

    public double x, y, z;

    public PositionedSound(double _x, double _y, double _z, String name, SoundCategory category) {
        super(Resources.sound(name), category, SoundInstance.createRandom());
        x = _x;
        y = _y;
        z = _z;
        updatePos();
    }

    public PositionedSound setVolume(float volume) {
        this.volume = volume;
        return this;
    }

    public PositionedSound setLoop() {
        this.repeat = true;
        return this;
    }

    public void stop() {
        this.setDone();
    }

    /** MovingSound#update of 1.12. */
    @Override
    public void tick() {
        updatePos();
    }

    /** The public x, y, z hide the sound position fields (xPosF... of 1.12, stored as floats). */
    private void updatePos() {
        super.x = (float) x;
        super.y = (float) y;
        super.z = (float) z;
    }

}
