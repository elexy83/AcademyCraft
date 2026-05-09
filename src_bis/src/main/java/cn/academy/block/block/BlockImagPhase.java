package cn.academy.block.block;

import net.minecraft.block.Block;

/**
 * Imaginary Phase block — a decorative/functional block representing solidified phase fluid.
 * TODO: implement fluid block variant when fluid system is ported.
 */
public class BlockImagPhase extends Block {
    public BlockImagPhase() {
        super(Block.Settings.create().strength(1.5f).luminance(state -> 7));
    }
}
