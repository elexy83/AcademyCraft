package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.AcademyCraft;
import cn.academy.Resources;
import cn.academy.enemy.client.BoneModel;
import cn.lambdalib2.util.GameTimer;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;

/**
 * Draws Shokuhou Misaki's remote control in 3D (client only): a slim black TV remote (models/entity/remote_control.bin,
 * made by tools/mentalout/remote_model.py), its infrared window and LED, the power button, the navigation ring
 * around her big round button with the star, the twelve numbered buttons and four colored ones. In the hands of a
 * player casting a skill, the skill's button sinks and lights up and the LED flickers (RemoteState); during an
 * incantation the button glows and the LED blinks. Placements previewed by tools/mentalout/remote_preview.py.
 */
public final class RemoteControlItemRender implements BuiltinItemRendererRegistry.DynamicItemRenderer {

    private static final Identifier TEXTURE = AcademyCraft.id("textures/items/remote_control_3d.png");
    private static final Identifier GLOW = Resources.getTexture("effects/mo_particle");
    /** How deep a button sinks (blocks, model space). */
    private static final float DEPTH = 0.22f / 16;

    @Override
    public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack ms, VertexConsumerProvider vcp,
                       int light, int overlay) {
        boolean firstPerson = mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND ||
                mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND;
        boolean held = firstPerson || mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND ||
                mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND;
        // what the remote of the player holding it is doing
        PlayerEntity holder = held ? holderOf(stack) : null;
        RemoteState.State st = holder != null ? RemoteState.get(holder) : null;
        double now = GameTimer.getTime();
        // in third person, the remote turns with the arm raising it toward the target (RemotePose)
        double raised = st != null && !firstPerson && RemotePose.gesturingStack(holder) == stack ?
                RemoteState.arm(st, now)[0] : 0;
        draw(mode, ms, vcp, light, overlay, st, now, raised);
    }

    /** The remote in that mode, its buttons as st has them at now (null: at rest), turned with the arm by raised. */
    public static void draw(ModelTransformationMode mode, MatrixStack ms, VertexConsumerProvider vcp, int light,
                            int overlay, RemoteState.State st, double now, double raised) {
        BoneModel m = BoneModel.get("remote_control");
        if (m == null) {
            return;
        }
        String button = st != null ? st.button : null;
        double depth = st != null ? RemoteState.depth(st, now) : 0, lit = st != null ? RemoteState.light(st, now) : 0;
        boolean led = st != null && RemoteState.led(st, now);

        ms.push();
        ms.translate(0.5f, 0.5f, 0.5f); // the middle of the item's block
        switch (mode) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
                // held low on the side, its top pointing forward, its buttons turned toward the eyes
                int s = mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND ? 1 : -1;
                ms.translate(-0.07f * s, 0.28f, -0.01f);
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-12 * s));
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-50));
                ms.scale(0.6f, 0.6f, 0.6f);
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                // in the fist, pointed forward and a little up, the buttons up (item frame: x right, y forward, z up)
                ms.translate(0, -0.11f, 0);
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (-90 * raised))); // along the raised arm
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-8));
                ms.translate(0, 0.08f, 0.02f); // the fist holds its lower part
                ms.scale(0.5f, 0.5f, 0.5f);
            }
            case GROUND -> {
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90));
                ms.scale(0.45f, 0.45f, 0.45f);
            }
            case FIXED -> {
                ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-25));
                ms.scale(0.72f, 0.72f, 0.72f);
            }
            default -> { // the inventory (and the head): standing diagonally, the buttons in front, a little turned
                ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-38));
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(28));
                ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-18));
                ms.scale(0.82f, 0.82f, 0.82f);
            }
        }

        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        Vector3f pressedAt = null;
        for (BoneModel.Part part : m.parts) {
            String name = m.names[part.bone()];
            Vector3f pv = m.pivots[part.bone()];
            boolean pressed = name.equals(button);
            boolean bright = pressed && lit > 0.05 || led && name.equals("led");
            if (pressed) {
                pressedAt = pv;
            }
            int l = bright ? LightmapTextureManager.MAX_LIGHT_COORDINATE : light;
            ms.push();
            ms.translate(pv.x, pv.y, pv.z - (pressed ? (float) depth * DEPTH : 0));
            MatrixStack.Entry en = ms.peek();
            float[] v = part.vertices();
            for (int k = 0; k < v.length; k += BoneModel.STRIDE) {
                vc.vertex(en, v[k], v[k + 1], v[k + 2]).color(1f, 1f, 1f, 1f).texture(v[k + 6], v[k + 7])
                        .overlay(overlay).light(l).normal(en, v[k + 3], v[k + 4], v[k + 5]);
            }
            ms.pop();
        }
        // the light of the clicked button, and of the LED
        VertexConsumer glow = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(GLOW));
        if (pressedAt != null && lit > 0.02) {
            int c = RemoteState.colorOf(button);
            float size = (RemoteState.EXTERIOR.equals(button) ? 3.4f : 2.6f) / 16;
            glowQuad(ms, glow, pressedAt.x, pressedAt.y, pressedAt.z + 0.45f / 16, size * (float) (0.8 + 0.4 * lit), c,
                     (float) (0.85 * lit), overlay);
        }
        if (led) {
            BoneModel.Part ledPart = null;
            for (BoneModel.Part part : m.parts) {
                if (m.names[part.bone()].equals("led")) {
                    ledPart = part;
                    break;
                }
            }
            if (ledPart != null) {
                Vector3f p = m.pivots[ledPart.bone()];
                glowQuad(ms, glow, p.x, p.y, p.z + 0.1f / 16, 1.6f / 16, 0xFF3030, 0.9f, overlay);
            }
        }
        ms.pop();
    }

    /** A soft glow lying on the face of the remote. */
    private static void glowQuad(MatrixStack ms, VertexConsumer vc, float x, float y, float z, float size, int rgb,
                                 float alpha, int overlay) {
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f, h = size / 2;
        MatrixStack.Entry en = ms.peek();
        int full = LightmapTextureManager.MAX_LIGHT_COORDINATE;
        vc.vertex(en, x - h, y - h, z).color(r, g, b, alpha).texture(0, 1).overlay(overlay).light(full).normal(en, 0, 0, 1);
        vc.vertex(en, x + h, y - h, z).color(r, g, b, alpha).texture(1, 1).overlay(overlay).light(full).normal(en, 0, 0, 1);
        vc.vertex(en, x + h, y + h, z).color(r, g, b, alpha).texture(1, 0).overlay(overlay).light(full).normal(en, 0, 0, 1);
        vc.vertex(en, x - h, y + h, z).color(r, g, b, alpha).texture(0, 0).overlay(overlay).light(full).normal(en, 0, 0, 1);
    }

    /** The player holding this very stack (the hands' stacks are distinct objects), if any. */
    private static PlayerEntity holderOf(ItemStack stack) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            return null;
        }
        if (mc.player != null && holds(mc.player, stack)) {
            return mc.player;
        }
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (holds(p, stack)) {
                return p;
            }
        }
        return null;
    }

    private static boolean holds(PlayerEntity p, ItemStack stack) {
        return p.getMainHandStack() == stack || p.getOffHandStack() == stack;
    }

}
