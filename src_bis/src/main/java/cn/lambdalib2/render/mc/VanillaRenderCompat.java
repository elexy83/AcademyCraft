package cn.lambdalib2.render.mc;

import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.RenderUtils;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.List;

/**
 * 1.12 vanilla render calls used by legacy (GL emulation) code, drawn in the current {@link GL11} matrix
 * (client only).
 */
public final class VanillaRenderCompat {

    private VanillaRenderCompat() {}

    /**
     * RenderItem#renderItemIntoGUI(stack, x, y) of 1.12: the item's GUI model at (x, y), 16x16
     * (setupGuiTransform: translate(x, y, 100), translate(8, 8, 0), scale(1, -1, 1), scale(16, 16, 16)).
     * 1.21 draws it with its own render layers, which leave blending and the depth test disabled.
     */
    public static void renderItemIntoGUI(ItemStack stack, int x, int y) {
        if (stack.isEmpty()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        renderItemIntoGUI(stack, x, y, mc.getItemRenderer().getModel(stack, mc.world, mc.player, 0));
    }

    /** RenderItem#renderItemModelIntoGUI(stack, x, y, model) of 1.12 (see {@link #renderItemIntoGUI(ItemStack, int, int)}). */
    public static void renderItemIntoGUI(ItemStack stack, int x, int y, BakedModel model) {
        if (stack.isEmpty()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        MatrixStack matrices = GL11.getMatrices();
        VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();

        matrices.push();
        matrices.translate(x, y, 100.0f);
        matrices.translate(8.0f, 8.0f, 0.0f);
        matrices.scale(1.0f, -1.0f, 1.0f);
        matrices.scale(16.0f, 16.0f, 16.0f);

        // 1.12 disabled the lighting for the models that aren't 3D in the GUI
        boolean flat = !model.isSideLit();
        if (flat) {
            DiffuseLighting.disableGuiDepthLighting();
        }
        mc.getItemRenderer().renderItem(stack, ModelTransformationMode.GUI, false, matrices, immediate,
                0xF000F0, OverlayTexture.DEFAULT_UV, model);
        immediate.draw();
        if (flat) {
            restoreItemLighting();
        }

        matrices.pop();
    }

    // ---- RenderHelper: the fixed function item lighting of 1.12 ----

    /** The light directions of RenderHelper#enableStandardItemLighting while it is on (null otherwise). */
    private static Vector3f standardLight0, standardLight1;

    /**
     * RenderHelper#enableStandardItemLighting of 1.12: two lights from (0.2, 1, -0.7) and (-0.2, 1, 0.7), which
     * OpenGL transformed by the modelview matrix current when they were set. 1.21's item shaders take the light
     * directions in the space of the vertex normals, the space of the emulated matrix stack: the directions are
     * transformed by its current matrix. The light power and the ambient term of these shaders are 1.12's (0.6, 0.4).
     */
    public static void enableStandardItemLighting() {
        GL11.enableStandardItemLighting();
        Matrix3f m = new Matrix3f(GL11.getModelView());
        standardLight0 = m.transform(new Vector3f(0.2f, 1.0f, -0.7f).normalize()).normalize();
        standardLight1 = m.transform(new Vector3f(-0.2f, 1.0f, 0.7f).normalize()).normalize();
        RenderSystem.setShaderLights(standardLight0, standardLight1);
    }

    /** RenderHelper#disableStandardItemLighting of 1.12: back to the lighting 1.21 draws the items of its screens with. */
    public static void disableStandardItemLighting() {
        GL11.disableStandardItemLighting();
        standardLight0 = standardLight1 = null;
        DiffuseLighting.enableGuiDepthLighting();
    }

    private static void restoreItemLighting() {
        if (standardLight0 != null) {
            RenderSystem.setShaderLights(standardLight0, standardLight1);
        } else {
            DiffuseLighting.enableGuiDepthLighting();
        }
    }

    /**
     * BlockRendererDispatcher#renderBlock(state, pos, world, buffer) + Tessellator#draw of 1.12 for a block with a
     * model, with the block atlas bound: the model's quads with the face shading (Forge's LightUtil.diffuseLight) as
     * vertex colors. 1.12 took the neighbour culling and the ambient occlusion from the world around the given position
     * (the world origin for its callers); here the block is drawn alone, as it was wherever that area wasn't loaded.
     */
    public static void renderBlockModel(BlockState state) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BakedModel model = mc.getBlockRenderManager().getModel(state);
        Random random = Random.create();

        RenderUtils.loadTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        GL11.glBegin(GL11.GL_QUADS);
        for (Direction dir : Direction.values()) {
            random.setSeed(42L);
            emit(model.getQuads(state, dir, random));
        }
        random.setSeed(42L);
        emit(model.getQuads(state, null, random));
        GL11.glEnd();
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static void emit(List<BakedQuad> quads) {
        for (BakedQuad quad : quads) {
            float shade = quad.hasShade() ? diffuseLight(quad.getFace()) : 1.0f;
            int[] data = quad.getVertexData();
            int stride = data.length / 4;
            for (int i = 0; i < 4; ++i) {
                int o = i * stride;
                float x = Float.intBitsToFloat(data[o]);
                float y = Float.intBitsToFloat(data[o + 1]);
                float z = Float.intBitsToFloat(data[o + 2]);
                float u = Float.intBitsToFloat(data[o + 4]);
                float v = Float.intBitsToFloat(data[o + 5]);
                GL11.glColor4f(shade, shade, shade, 1);
                GL11.glTexCoord2f(u, v);
                GL11.glVertex3f(x, y, z);
            }
        }
    }

    /** LightUtil.diffuseLight of Forge 1.12 */
    private static float diffuseLight(Direction side) {
        switch (side) {
            case DOWN:
                return .5f;
            case UP:
                return 1f;
            case NORTH:
            case SOUTH:
                return .8f;
            default:
                return .6f;
        }
    }

}
