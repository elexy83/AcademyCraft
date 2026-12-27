package cn.academy.enemy.client;

import cn.academy.enemy.EntityPoweredSuit;
import cn.academy.enemy.ItemRevolverShotgun;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the anti-barrier revolver shotgun item (client only) with the gun of the HsPS-15 model, the same as the
 * suits hold: in the hands (first and third person), in the inventory, on the ground and in item frames. Its drum
 * shows the shells fired; in first person, a shot kicks the gun and turns the drum to the next chamber, and a reload
 * (even a partial one) spins it. The placements are previewed outside the game by tools/hsps15/gun_item_preview.py.
 */
public final class RevolverShotgunItemRender implements BuiltinItemRendererRegistry.DynamicItemRenderer {

    /** The middle of the gun (gun space). */
    private static final Vector3f MIDDLE = new Vector3f(0, 0.03f, 0.34f);
    /** Gun space to the frame of an item held in third person (x: the holder's right, y: forward, z: up). */
    private static final Matrix4f HELD = new Matrix4f(-1, 0, 0, 0, 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 1);

    private BoneModel model;
    private int gun, drum;

    @Override
    public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack ms, VertexConsumerProvider vertexConsumers,
                       int light, int overlay) {
        BoneModel m = SuitModel.get();
        if (m == null) {
            return;
        }
        if (model != m) {
            model = m;
            gun = m.bone("gun");
            drum = m.bone("drum");
        }
        boolean firstPerson = mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND ||
                mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND;
        // the drum: one chamber per shell fired; in first person, the last shot or reload is animated
        int shots = ItemRevolverShotgun.DRUM - ItemRevolverShotgun.getDrum(stack);
        float drumDeg = shots * 60, kick = 0;
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (firstPerson && player != null) {
            float pt = MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true);
            float p = player.getItemCooldownManager().getCooldownProgress(stack.getItem(), pt);
            if (p > 0) {
                if (ItemRevolverShotgun.wasReloaded(stack)) { // the drum spins twice, back to its place
                    drumDeg += smooth(1 - p) * 720;
                } else if (shots > 0) { // fired: the drum turns to the next chamber, the gun kicks up and back
                    drumDeg = (shots - 1 + smooth((1 - p) / 0.25f)) * 60;
                    kick = 1 - smooth((1 - p) / 0.35f);
                }
            }
        }

        ms.push();
        ms.translate(0.5f, 0.5f, 0.5f); // the middle of the item's block
        switch (mode) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
                int s = mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND ? 1 : -1;
                ms.translate(-0.15f * s, 0.17f, 0.12f);
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 + 5 * s));
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-3));
                ms.scale(0.62f, 0.62f, 0.62f);
                ms.translate(0, 0, -0.12f * kick);
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-14 * kick));
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                // the grip in the fist, the barrel forward (the raised arm of the item pose compensated)
                ms.translate(0, -0.11f, 0);
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-18));
                ms.multiplyPositionMatrix(HELD);
                ms.scale(0.62f, 0.62f, 0.62f);
            }
            case GROUND -> {
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90));
                ms.scale(0.42f, 0.42f, 0.42f);
                ms.translate(-MIDDLE.x, -MIDDLE.y, -MIDDLE.z);
            }
            case FIXED -> {
                ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(28));
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90));
                ms.scale(0.95f, 0.95f, 0.95f);
                ms.translate(-MIDDLE.x, -MIDDLE.y, -MIDDLE.z);
            }
            default -> { // the inventory (and the head, or none): a three quarter side view, diagonal
                ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(28));
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(70));
                ms.scale(1.02f, 1.02f, 1.02f);
                ms.translate(-MIDDLE.x, -MIDDLE.y, -MIDDLE.z);
            }
        }
        Matrix4f[] w = new Matrix4f[m.names.length];
        w[gun] = new Matrix4f();
        w[drum] = new Matrix4f().translate(new Vector3f(m.pivots[drum]).sub(m.pivots[gun]))
                .rotateZ((float) Math.toRadians(drumDeg));
        // (the gun has no camouflage: it is the same in all the textures)
        m.draw(ms, w, vertexConsumers.getBuffer(PoweredSuitRender.layer(EntityPoweredSuit.CAMOS[0])), PoweredSuitRender.WHITE,
                k -> true, true, true, light, overlay);
        ms.pop();
    }

    private static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

}
