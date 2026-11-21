package cn.academy.client.render.util;

import cn.lambdalib2.render.legacy.GL11;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;

/**
 * The biped model of 1.12 (ModelBiped(0.0f), 64x32 texture) drawn in its default pose with the legacy GL emulation,
 * in the current matrix and color, with the bound texture / program (client only).
 * <p>
 * 1.21's biped model data has the same boxes and texture offsets as 1.12's ModelBiped: its parts emit their quads to
 * the GL emulation (ModelRenderer#render(0.0625f) of 1.12 drew them with the current GL state as well).
 */
public class SimpleModelBiped {

    private final ModelPart head, body, rightArm, leftArm, rightLeg, leftLeg, headwear;

    public SimpleModelBiped() {
        ModelPart root = TexturedModelData.of(BipedEntityModel.getModelData(Dilation.NONE, 0.0F), 64, 32).createModel();
        head = root.getChild("head");
        headwear = root.getChild("hat");
        body = root.getChild("body");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public void draw() {
        MatrixStack matrices = new MatrixStack();
        GL11.glBegin(GL11.GL_QUADS);
        for (ModelPart part : new ModelPart[] { head, body, rightArm, leftArm, rightLeg, leftLeg, headwear }) {
            part.render(matrices, LegacyVertices.INSTANCE, 0xF000F0, 0);
        }
        GL11.glEnd();
    }

    /** Sends the model's vertices (position + texture) to the GL emulation, which uses its own color. */
    private enum LegacyVertices implements VertexConsumer {
        INSTANCE;

        @Override
        public void vertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                           float normalX, float normalY, float normalZ) {
            GL11.glTexCoord2f(u, v);
            GL11.glVertex3f(x, y, z);
        }

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            GL11.glVertex3f(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            GL11.glTexCoord2f(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }
    }

}
