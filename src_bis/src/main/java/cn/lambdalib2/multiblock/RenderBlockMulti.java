package cn.lambdalib2.multiblock;

import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyTileRender;
import net.minecraft.block.entity.BlockEntity;

/**
 * Port of LambdaLib2 RenderBlockMulti (client only): renders the multi block at its origin, rotated.
 * The rendering way belongs to its subclasses.
 * <p>
 * 1.21: a {@link LegacyTileRender}, so the 1.12 (x, y, z) are the block position relative to the render position.
 *
 * @author WeathFolD
 */
public abstract class RenderBlockMulti<T extends BlockEntity> extends LegacyTileRender<T> {

    public RenderBlockMulti() {
    }

    @Override
    public void render(T te, double x, double y, double z, float partialTicks,
                       int destroyStage, float alpha) {
        if (!(te.getCachedState().getBlock() instanceof BlockMulti))
            return;

        BlockMulti bm = (BlockMulti) te.getCachedState().getBlock();
        InfoBlockMulti inf = ((IMultiTile) te).getBlockInfo();

        if (inf == null || !inf.isLoaded() || inf.subID != 0)
            return;
        GL11.glPushMatrix();
        double[] off = bm.getPivotOffset(inf);
        double[] off2 = bm.rotCenters[inf.dir.ordinal()];
        GL11.glTranslated(x + off[0] + off2[0], y + 0 + off2[1], z + off[1] + off2[2]);
        // GL11.glTranslated(x, y, z);
        GL11.glRotated(bm.getRotation(inf), 0, 1, 0);
        drawAtOrigin(te);
        GL11.glPopMatrix();
    }

    public abstract void drawAtOrigin(T te);

}
