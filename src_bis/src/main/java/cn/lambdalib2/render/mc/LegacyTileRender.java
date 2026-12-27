package cn.lambdalib2.render.mc;

import cn.lambdalib2.render.legacy.GL11;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Base class for block entity renderers ported from 1.12's TileEntitySpecialRenderer&lt;T&gt; (client only).
 * {@link #render(BlockEntity, double, double, double, float, int, float)} keeps the 1.12 signature and receives the
 * same block position as in 1.12, relative to the render position ({@link RenderManagerCompat}), with the 1.12 world
 * render state established around it ({@link GL11#beginLegacyRender()}).
 */
public abstract class LegacyTileRender<T extends BlockEntity> implements BlockEntityRenderer<T> {

    /** Packed light of the current render call (for renderers that want world lighting). */
    protected int currentLight;

    /** Vertex consumers of the current render call (for renderers that draw vanilla models). */
    protected VertexConsumerProvider currentVertexConsumers;

    /** The Forge render pass of the current render call (ForgeHooksClient.getRenderPass). */
    protected int currentPass;

    protected LegacyTileRender() {
    }

    protected LegacyTileRender(BlockEntityRendererFactory.Context ctx) {
    }

    @Override
    public final void render(T te, float partialTicks, MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                             int light, int overlay) {
        // 1.12 passed the block position relative to the render position (see RenderManagerCompat); the 1.21
        // dispatcher has translated the stack to the block, so (-x, -y, -z) brings it back to the 1.12 origin.
        RenderManagerCompat rm = RenderManagerCompat.instance;
        rm.update(net.minecraft.client.MinecraftClient.getInstance().gameRenderer.getCamera(), partialTicks);
        double x = te.getPos().getX() - rm.renderPosX, y = te.getPos().getY() - rm.renderPosY, z = te.getPos().getZ() - rm.renderPosZ;

        // Forge render passes (TileEntity#shouldRenderInPass): pass 1 is deferred after the translucent terrain
        boolean pass0, pass1;
        if (te instanceof IRenderPass) {
            pass0 = ((IRenderPass) te).shouldRenderInPass(0);
            pass1 = ((IRenderPass) te).shouldRenderInPass(1);
        } else {
            pass0 = true;
            pass1 = false;
        }

        matrices.push();
        matrices.translate(-x, -y, -z);
        if (pass1) {
            MatrixStack deferred = new MatrixStack();
            deferred.peek().getPositionMatrix().set(matrices.peek().getPositionMatrix());
            deferred.peek().getNormalMatrix().set(matrices.peek().getNormalMatrix());
            double cx = x + 0.5, cy = y + 0.5, cz = z + 0.5; // sorted by the distance of the block's center
            LegacyEntityRender.enqueuePass1(
                    () -> renderInPass(te, deferred, vertexConsumers, light, x, y, z, partialTicks, 1),
                    cx * cx + cy * cy + cz * cz);
        }
        if (pass0) {
            renderInPass(te, matrices, vertexConsumers, light, x, y, z, partialTicks, 0);
        }
        matrices.pop();
    }

    private void renderInPass(T te, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                              double x, double y, double z, float partialTicks, int pass) {
        currentLight = light;
        currentVertexConsumers = vertexConsumers;
        currentPass = pass;
        GL11.pushContext(matrices);
        // TileEntityRendererDispatcher#render: the lightmap at the tile entity's light
        GL11.beginWorldRender(pass, light);
        try {
            render(te, x, y, z, partialTicks, -1, 1.0f);
        } finally {
            GL11.endLegacyRender();
            GL11.popContext();
        }
    }

    /** 1.12 TileEntitySpecialRenderer#render */
    public abstract void render(T te, double x, double y, double z, float partialTicks, int destroyStage, float alpha);

    /**
     * Calls the 1.12 render method from another legacy renderer (e.g. the tile entity carried by an EntityBlock): the
     * GL context and state are the caller's.
     */
    public void renderLegacy(T te, double x, double y, double z, float partialTicks, int destroyStage, float alpha,
                             int light, VertexConsumerProvider vertexConsumers) {
        currentLight = light;
        currentVertexConsumers = vertexConsumers;
        render(te, x, y, z, partialTicks, destroyStage, alpha);
    }

    @Override
    public boolean rendersOutsideBoundingBox(T blockEntity) {
        return true;
    }
}
