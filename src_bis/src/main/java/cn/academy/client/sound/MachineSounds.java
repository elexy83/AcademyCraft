package cn.academy.client.sound;

import net.minecraft.block.entity.BlockEntity;

/**
 * Client: the looping work sound of a machine (updateSounds of TileMetalFormer / TileImagFusor, which were
 * @SideOnly(CLIENT) in 1.12). The sound is kept by the tile entity as an Object so that the common class doesn't link
 * client classes.
 */
public final class MachineSounds {

    private MachineSounds() {}

    /**
     * @param current the sound playing (a {@link PositionedSound}), or null
     * @return the sound playing after the update
     */
    public static Object update(BlockEntity te, Object current, boolean play, String name, float volume) {
        PositionedSound sound = (PositionedSound) current;
        if(sound != null && !play) {
            sound.stop();
            sound = null;
        } else if(sound == null && play) {
            sound = new TileEntitySound(te, name).setLoop().setVolume(volume);
            ACSounds.playClient(sound);
        }
        return sound;
    }

}
