package cn.academy.client.sound;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.sound.SoundCategory;

/**
 * Plays sound on a certain TileEntity. Automatically stops when it is invalid.
 */
public class TileEntitySound extends PositionedSound {

    private final BlockEntity te;

    public TileEntitySound(BlockEntity _te, String name) {
        super(_te.getPos().getX() +.5, _te.getPos().getY() + .5, _te.getPos().getZ() + .5,
            name, SoundCategory.BLOCKS);
        te = _te;
    }

    @Override
    public void tick() {
        super.tick();

        if (te.isRemoved()) {
            stop();
        }
    }
}
