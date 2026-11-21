package cn.academy.client.render.entity;

import cn.academy.AcademyCraft;
import cn.academy.entity.EntityBlock;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.render.mc.LegacyTileRender;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

/**
 * @author WeAthFolD
 */
public class RenderEntityBlock extends LegacyEntityRender<EntityBlock> {

    public RenderEntityBlock(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void doRender(EntityBlock e, double x, double y,
            double z, float pt, float b) {
        if (e.block == null)
            return;

        // Entity#getPosition of 1.12 (posY + 0.5): the world position the block is lit and culled for
        BlockPos bp = BlockPos.ofFloored(e.getX(), e.getY() + 0.5, e.getZ());

        // GlStateManager.disableLighting(): the block layer has no diffuse lighting
        GL11.glPushMatrix();

        GL11.glTranslated(x, y, z);

        GL11.glRotatef(MathUtils.lerpf(e.lastYaw, e.yaw, pt), 0, 1, 0);
        GL11.glRotatef(MathUtils.lerpf(e.lastPitch, e.pitch, pt), 1, 0, 0);

        // 1.12 vertices were at the block position (translate(-bp - 0.5)); 1.21 block vertices are local to the block
        GL11.glTranslated(-0.5, -0.5, -0.5);

        // 1.12 drew the BLOCK format quads in the entity pass (alpha test 0.1, no blending): the cutout layer.
        // renderBlock checks the sides against the world (cull = true) like BlockModelRenderer#renderModel did.
        MinecraftClient.getInstance().getBlockRenderManager().renderBlock(
            e._blockState, bp, e.getWorld(), GL11.getMatrices(),
            currentVertexConsumers.getBuffer(RenderLayer.getCutout()), true, Random.create());

        GL11.glPopMatrix();

        if(e.tileEntity != null) {
            ensureBlockType(e.tileEntity, e.block, e);
            BlockEntityRenderer<BlockEntity> tesr = MinecraftClient.getInstance().getBlockEntityRenderDispatcher().get(e.tileEntity);
            if(tesr != null) {
                try {
                    if (tesr instanceof LegacyTileRender) {
                        ((LegacyTileRender<BlockEntity>) tesr).renderLegacy(e.tileEntity, x - 0.5, y, z - 0.5, pt, 0, 1.0f,
                            currentLight, currentVertexConsumers);
                    } else {
                        MatrixStack matrices = GL11.getMatrices();
                        matrices.push();
                        matrices.translate(x - 0.5, y, z - 0.5);
                        tesr.render(e.tileEntity, pt, matrices, currentVertexConsumers, currentLight, OverlayTexture.DEFAULT_UV);
                        matrices.pop();
                    }
                } catch(Exception ex) {
                    AcademyCraft.log.error("Error handling EntityBlock TE rendering: " + tesr.getClass());
                    ex.printStackTrace();
                }
            }
        }
    }

    /** 1.12 set TileEntity#blockType by reflection; 1.21 block entities cache their block state. */
    private void ensureBlockType(BlockEntity te, Block block, EntityBlock e) {
        if (te.getCachedState().getBlock() == block)
            return;
        te.setCachedState(e._blockState);
    }

    @Override
    protected Identifier getEntityTexture(EntityBlock entity) {
        return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    }
}
