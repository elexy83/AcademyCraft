package cn.academy.client.render.block;

import cn.academy.Resources;
import cn.academy.block.tileentity.TileImagPhase;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.Tessellator;
import cn.lambdalib2.render.mc.LegacyTileRender;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RenderUtils;
import cn.academy.block.block.ACFluids;
import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: rendered in Forge's pass 1 (TileImagPhase), after the translucent terrain.
 */
public class RenderImagPhaseLiquid extends LegacyTileRender<TileImagPhase> {

    /** @RegTileEntityRender(TileImagPhase.class) */
    public static RenderImagPhaseLiquid instance = new RenderImagPhaseLiquid();

    private Identifier[] layers;

    private Tessellator t;

    public RenderImagPhaseLiquid() {
        t = Tessellator.instance;
        layers = Resources.getEffectSeq("imag_proj_liquid", 3);
    }

    /**
     * BlockFluidRenderer#getFluidHeight(world, pos, Material.WATER) of 1.12 (Material.WATER: the liquids of the
     * minecraft:water fluid tag). The 1.12 level of a block is read as BlockLiquid.LEVEL; see {@link #legacyLevel}.
     */
    private float getFluidHeight(BlockView blockAccess, BlockPos blockPosIn) {
        int i = 0;
        float f = 0.0F;

        for (int j = 0; j < 4; ++j) {
            BlockPos blockpos = blockPosIn.add(-(j & 1), 0, -(j >> 1 & 1));

            if (isWaterMaterial(blockAccess.getBlockState(blockpos.up()))) {
                return 1.0F;
            }

            BlockState iblockstate = blockAccess.getBlockState(blockpos);

            if (!isWaterMaterial(iblockstate)) {
                if (!iblockstate.isSolid()) {
                    ++f;
                    ++i;
                }
            } else {
                int k = legacyLevel(iblockstate);

                if (k >= 8 || k == 0) {
                    f += getLiquidHeightPercent(k) * 10.0F;
                    i += 10;
                }

                f += getLiquidHeightPercent(k);
                ++i;
            }
        }

        return 1.0F - f / (float) i;
    }

    private static boolean isWaterMaterial(BlockState state) {
        return state.getBlock() instanceof FluidBlock && state.getFluidState().isIn(FluidTags.WATER);
    }

    /**
     * The 1.12 LEVEL of a liquid block: vanilla water keeps its values; the phase liquid was a Forge classic fluid with
     * 3 quanta (source 0, then 1, 2; falling 1), its 1.21 levels are 0, 3, 6 (falling 8+).
     */
    private static int legacyLevel(BlockState state) {
        int level = state.get(FluidBlock.LEVEL);
        if (!state.getFluidState().getFluid().matchesType(ACFluids.STILL)) {
            return level;
        }
        return level == 0 ? 0 : level >= 8 ? 1 : level / 3;
    }

    /** BlockLiquid#getLiquidHeightPercent of 1.12 */
    private static float getLiquidHeightPercent(int meta) {
        if (meta >= 8) {
            meta = 0;
        }
        return (float) (meta + 1) / 9.0F;
    }

    @Override
    public void render(TileImagPhase te, double x,
            double y, double z, float w, int destroyStage, float alpha_) {
        if(!(te.getCachedState().getBlock() instanceof FluidBlock))
            return;

        BlockPos p = te.getPos();
        double distSq = MinecraftClient.getInstance().player.squaredDistanceTo(p.getX() + .5, p.getY() + .5, p.getZ() + .5);
        double alpha = 1 / (1 + 0.2 * Math.pow(distSq, 0.5));

        if(alpha < 1E-1)
            return;

        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);

        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);

        GL11.glColor4d(1, 1, 1, alpha);

        GL11.disableStandardItemLighting();
        // OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.defaultTexUnit, 240f, 240f): unit 0's texture coordinates
        GL11.glTexCoord2f(240f, 240f);
        double ht = 1.2 * Math.sqrt(
            getFluidHeight(te.getWorld(), p)
        );

        GL11.glEnable(GL11.GL_BLEND);
        drawLayer(0, -0.3 * ht , 0.3, 0.2, 0.7);
        drawLayer(1, 0.35 * ht, 0.3, 0.05, 0.7);
        if(ht > 0.5)
            drawLayer(2, 0.7 * ht, 0.1, 0.25, 0.7);

        GL11.enableStandardItemLighting();
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(true);

        GL11.glPopMatrix();
    }

    private void drawLayer(int layer, double height, double vx, double vz, double density) {
        double time = GameTimer.getTime();
        double du = (time * vx) % 1;
        double dv = (time * vz) % 1;

        RenderUtils.loadTexture(layers[layer]);
        GL11.setLightmapTextureCoords(240f, 240f);
        t.startDrawingQuads();
        t.addVertexWithUV(0, height, 0, du, dv);
        t.addVertexWithUV(1, height, 0, du + density, dv);
        t.addVertexWithUV(1, height, 1, du + density, dv + density);
        t.addVertexWithUV(0, height, 1, du, dv + density);
        t.draw();
    }

}
