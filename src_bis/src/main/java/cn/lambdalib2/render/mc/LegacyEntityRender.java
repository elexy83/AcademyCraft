package cn.lambdalib2.render.mc;

import cn.lambdalib2.render.legacy.GL11;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class for entity renderers ported from 1.12's Render&lt;T&gt; (client only).
 * <p>
 * {@link #doRender(Entity, double, double, double, float, float)} keeps the 1.12 signature and receives the same
 * (x, y, z) as in 1.12, relative to the render position ({@link RenderManagerCompat}): the MatrixStack that the 1.21
 * dispatcher translated to the entity is moved back to that origin, so the original glTranslated(x, y, z) calls stay
 * valid. The MatrixStack is the base of the {@link GL11} emulation during the call, and the 1.12 world render state
 * is established around it ({@link GL11#beginWorldRender(int, int)}: depth, culling, blending of the pass, and the
 * fixed function lighting, lightmap and fog of 1.12's entity rendering).
 * <p>
 * Forge render passes: an entity implementing {@link IRenderPass} may render in pass 1, which is deferred until the
 * translucent terrain has been drawn ({@link #renderPass1(WorldRenderContext)}, called from LambdaLib2Client), like
 * 1.12's second renderEntities call.
 * {@link #renderManager} mimics the 1.12 RenderManager fields used by billboards (playerViewX / playerViewY).
 */
public abstract class LegacyEntityRender<T extends Entity> extends EntityRenderer<T> {

    /** The 1.12 RenderManager (view angles and render position of the frame), shared by all renderers. */
    protected static final RenderManagerCompat renderManager = RenderManagerCompat.instance;

    /** A pass 1 render, with the squared distance of what it draws to the camera. */
    private record Pass1(double distSq, Runnable render) {}

    /** Pass 1 renders of the current frame. */
    private static final List<Pass1> pass1Queue = new ArrayList<>();

    /** Packed light of the current render call (for renderers that want world lighting). */
    protected int currentLight;

    /** Vertex consumers of the current render call (for renderers that draw vanilla models). */
    protected VertexConsumerProvider currentVertexConsumers;

    /** The Forge render pass of the current render call (ForgeHooksClient.getRenderPass). */
    protected int currentPass;

    protected LegacyEntityRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public final void render(T entity, float yaw, float tickDelta, MatrixStack matrices,
                             VertexConsumerProvider vertexConsumers, int light) {
        renderManager.update(this.dispatcher.camera, tickDelta);

        // 1.12 passed the position relative to the render position (see RenderManagerCompat); the 1.21 dispatcher has
        // translated the stack to the entity, so (-x, -y, -z) brings it back to the 1.12 origin.
        double x = MathHelper.lerp(tickDelta, entity.lastRenderX, entity.getX()) - renderManager.renderPosX;
        double y = MathHelper.lerp(tickDelta, entity.lastRenderY, entity.getY()) - renderManager.renderPosY;
        double z = MathHelper.lerp(tickDelta, entity.lastRenderZ, entity.getZ()) - renderManager.renderPosZ;

        boolean pass0, pass1;
        if (entity instanceof IRenderPass) {
            pass0 = ((IRenderPass) entity).shouldRenderInPass(0);
            pass1 = ((IRenderPass) entity).shouldRenderInPass(1);
        } else {
            pass0 = true;
            pass1 = false;
        }

        matrices.push();
        matrices.translate(-x, -y, -z);
        if (pass1) {
            // Copy of the stack at the render position, used after the translucent terrain
            MatrixStack deferred = new MatrixStack();
            deferred.peek().getPositionMatrix().set(matrices.peek().getPositionMatrix());
            deferred.peek().getNormalMatrix().set(matrices.peek().getNormalMatrix());
            pass1Queue.add(new Pass1(x * x + y * y + z * z,
                    () -> renderInPass(entity, deferred, vertexConsumers, light, x, y, z, yaw, tickDelta, 1)));
        }
        if (pass0) {
            renderInPass(entity, matrices, vertexConsumers, light, x, y, z, yaw, tickDelta, 0);
        }
        matrices.pop();
    }

    private void renderInPass(T entity, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                              double x, double y, double z, float yaw, float partialTicks, int pass) {
        currentVertexConsumers = vertexConsumers;
        currentLight = light;
        currentPass = pass;
        GL11.pushContext(matrices);
        // RenderManager#renderEntityStatic: the lightmap at the entity's light, full for a burning entity
        GL11.beginWorldRender(pass, entity.isOnFire() ?
                net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE : light);
        try {
            doRender(entity, x, y, z, yaw, partialTicks);
        } finally {
            GL11.endLegacyRender();
            GL11.popContext();
        }
    }

    /** Defers a pass 1 render (entity or tile entity) until the translucent terrain has been drawn. */
    public static void enqueuePass1(Runnable render) {
        enqueuePass1(render, 0);
    }

    /** Same, with the squared distance of what it draws to the camera (the far ones are drawn first). */
    public static void enqueuePass1(Runnable render, double distSq) {
        pass1Queue.add(new Pass1(distSq, render));
    }

    /** Forgets the pass 1 renders of a frame that didn't reach the translucent terrain. */
    public static void beginFrame() {
        pass1Queue.clear();
    }

    /** The second renderEntities call of 1.12 (after the translucent terrain). */
    public static void renderPass1(WorldRenderContext context) {
        if (pass1Queue.isEmpty()) {
            return;
        }
        // Port addition: sorted from far to near. These renders blend without writing the depth, so a translucent
        // thing drawn later would cover a nearer one (e.g. the glass of a machine over the wings in front of it).
        List<Pass1> renders = new ArrayList<>(pass1Queue);
        pass1Queue.clear();
        renders.sort((a, b) -> Double.compare(b.distSq(), a.distSq()));
        for (Pass1 r : renders) {
            r.render().run();
        }
        // Vanilla models drawn by pass 1 renderers
        if (context.consumers() instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw();
        }
    }

    /**
     * 1.12 Render#doRender, with the same (x, y, z) as 1.12 (the GL matrix is at the 1.12 render position).
     */
    public abstract void doRender(T entity, double x, double y, double z, float yaw, float partialTicks);

    /** 1.12 Render#getEntityTexture */
    protected Identifier getEntityTexture(T entity) {
        return null;
    }

    @Override
    public Identifier getTexture(T entity) {
        return getEntityTexture(entity);
    }
}
