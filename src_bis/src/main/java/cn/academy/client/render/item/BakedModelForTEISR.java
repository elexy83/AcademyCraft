package cn.academy.client.render.item;

import cn.lambdalib2.render.legacy.GL11;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.joml.Matrix4f;

/**
 * 1.21 counterpart of the original BakedModelForTEISR (client only).
 * <p>
 * In 1.12 the item got a baked model that renders nothing ({@code isBuiltInRenderer}) and that returned, from
 * {@code handlePerspective}, a matrix per TransformType; Forge multiplied it onto the GL matrix (mirrored on X for
 * the left hand), RenderItem translated by (-.5, -.5, -.5) and the TileEntityItemStackRenderer drew the item.
 * <p>
 * In 1.21 the item model is {@code builtin/entity} without display transforms, so 1.21 only applies the
 * translate(-.5, -.5, -.5). This renderer puts the mapped matrix back where Forge applied it, establishes the GL state
 * RenderItem had set for the TEISR, then runs it with the GL emulation.
 */
public class BakedModelForTEISR implements BuiltinItemRendererRegistry.DynamicItemRenderer {

    /** TileEntityItemStackRenderer#renderByItem of 1.12. Draws with the {@link GL11} emulation. */
    public interface TEISR {
        void renderByItem(ItemStack stack);
    }

    /** ForgeHooksClient#flipX */
    private static final Matrix4f flipX = new Matrix4f().m00(-1);

    private final Matrix4f[] _transformMapping = new Matrix4f[ModelTransformationMode.values().length];

    private final TEISR _teisr;

    public Runnable fiddleRuntime;

    public BakedModelForTEISR(TEISR teisr) {
        _teisr = teisr;
    }

    /**
     * RenderHelper#enableGUIStandardItemLighting of 1.12: the standard lights rotated by -30 degrees around Y then 165
     * around X, in eye space (the GUI's modelview has no rotation).
     */
    private static final org.joml.Vector3f GUI_LIGHT0, GUI_LIGHT1;

    static {
        org.joml.Matrix3f m = new org.joml.Matrix3f().rotationY((float) Math.toRadians(-30))
            .rotateX((float) Math.toRadians(165));
        GUI_LIGHT0 = m.transform(new org.joml.Vector3f(GL11.STANDARD_LIGHT0)).normalize();
        GUI_LIGHT1 = m.transform(new org.joml.Vector3f(GL11.STANDARD_LIGHT1)).normalize();
    }

    public void mapTransform(ModelTransformationMode type, Matrix4f mat) {
        _transformMapping[type.ordinal()] = mat;
    }

    @Override
    public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        if (fiddleRuntime != null)
            fiddleRuntime.run();

        matrices.push();
        Matrix4f mat = _transformMapping[mode.ordinal()];
        if (mat != null) {
            // ForgeHooksClient#handleCameraTransforms, applied before RenderItem's translate(-.5, -.5, -.5)
            Matrix4f matrix = new Matrix4f(mat);
            boolean leftHandHackery = mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND ||
                mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND;
            if (leftHandHackery) {
                matrix = new Matrix4f(flipX).mul(matrix).mul(flipX);
            }
            matrices.translate(0.5f, 0.5f, 0.5f);
            matrices.multiplyPositionMatrix(matrix);
            matrices.translate(-0.5f, -0.5f, -0.5f);
        }

        GL11.pushContext(matrices);
        GL11.beginLegacyRender();
        try {
            // The lighting of the context (the TEISR models are 3D): RenderHelper#enableGUIStandardItemLighting in the
            // GUI; elsewhere the standard item lighting with the world's light directions (in first person
            // ItemRenderer#rotateArroundXAndY sets it up with the same directions), the lightmap at the holder's light
            // and, in the world, the fog
            GL11.glEnable(GL11.GL_LIGHTING);
            if (mode == ModelTransformationMode.GUI) {
                GL11.setStandardLights(GUI_LIGHT0, GUI_LIGHT1);
            } else {
                GL11.setStandardLights(GL11.STANDARD_LIGHT0, GL11.STANDARD_LIGHT1);
                GL11.enableLightmap();
                GL11.setLightmapTextureCoords(light & 0xFFFF, (light >>> 16) & 0xFFFF);
                if (!mode.isFirstPerson()) {
                    GL11.glEnable(GL11.GL_FOG);
                }
            }

            // RenderItem#renderItemModel / renderItemModelIntoGUI: color(1, 1, 1, 1), alpha test 0.1 and blending
            GL11.glEnable(GL11.GL_BLEND);
            if (mode == ModelTransformationMode.GUI) {
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            } else {
                RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            }
            GL11.glColor4f(1, 1, 1, 1);
            _teisr.renderByItem(stack);
        } finally {
            GL11.endLegacyRender();
            GL11.popContext();
            matrices.pop();
        }
    }
}
