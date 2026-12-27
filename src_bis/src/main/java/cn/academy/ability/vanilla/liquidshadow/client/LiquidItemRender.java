package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.ability.vanilla.liquidshadow.item.LiquidItems;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;

/**
 * Draws the items of Liquid Shadow in liquid metal (client only): the sword of Liquid Blade and the pickaxe of Liquid
 * Pick modelled as on the sheets (LiquidModel), taking shape in the hand when they are made (the liquid of the
 * animatics running out of the fist, LiquidForms: 0.47 s, 21D's "shling"); the capsules (LiquidShapes). Laid along the
 * diagonal of the item like a sprite, the hand where a sprite's grip is, so that the display transforms of their
 * models (those of vanilla's handheld items) hold them like tools; seen from outside at the size of the sheets.
 * The glint of enchanted ones (Enchanted Alloy) stays, in its own buffer.
 */
public final class LiquidItemRender implements BuiltinItemRendererRegistry.DynamicItemRenderer {

    public static final int SWORD = 0, PICKAXE = 1, CAPSULE = 2;
    /** The time a tool takes to take shape. */
    private static final double FORM = 0.47;
    private static final double C = Math.sqrt(0.5);

    private final int kind;
    private final LiquidModel.Pose pose = new LiquidModel.Pose();
    private final Pulse pulse = new Pulse();

    public LiquidItemRender(int kind) {
        this.kind = kind;
    }

    @Override
    public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack ms, VertexConsumerProvider vcp,
                       int light, int overlay) {
        // the glint's own buffer: getDirectGlint() has none, it would share the one of the metal and garble both
        VertexConsumer vc = ItemRenderer.getItemGlintConsumer(vcp, LiquidMetal.LAYER, true, stack.hasGlint());
        LiquidMetal.refreshView();
        boolean gui = mode == ModelTransformationMode.GUI;
        MatrixStack.Entry en = ms.peek();
        LiquidShapes.Sink sink = g -> LiquidMetal.draw(g, vc, en.getPositionMatrix(), en.getNormalMatrix(), light, gui, 0);
        if (kind == CAPSULE) {
            LiquidShapes.capsule(sink, GameTimer.getTime());
            return;
        }
        // the hand where the grip of a sprite is, the tool along the diagonal, its edge (its points) across it
        double h = kind == SWORD ? 0.17 : 0.2;
        boolean outside = mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND ||
                mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND;
        double k = outside ? 1 / 0.85 : 1; // (the handheld display scales by 0.85)
        pose.set(new double[] { h, h, 0.5 }, new double[] { C, C, 0 }, new double[] { C, -C, 0 }, k);
        double age = age(stack);
        if (age >= 0 && age < FORM) {
            double g = LiquidForms.ease(age / FORM);
            if (kind == SWORD) {
                LiquidForms.blade(sink, pose, g);
            } else {
                LiquidForms.pick(sink, pose, g);
            }
            return;
        }
        LiquidModel m = LiquidModel.get(kind == SWORD ? LiquidModel.BLADE : LiquidModel.PICK);
        if (m != null) {
            double dt = age - FORM; // it sets: a small overshoot
            pulse.k = age >= 0 && dt < 0.4 ? 1 + 0.03 * Math.exp(-dt / 0.1) * Math.cos(dt * 60) : 1;
            m.draw(vc, en.getPositionMatrix(), en.getNormalMatrix(), light, gui, 0, pose, pulse.k != 1 ? pulse : null,
                    1, 1, 1);
        }
    }

    /** Seconds since the tool (or the armor) was made (LiquidItems#markFormed), -1 if unknown. */
    static double age(ItemStack stack) {
        long formed = LiquidItems.formedAt(stack);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (formed < 0 || mc.world == null) {
            return -1;
        }
        double ticks = mc.world.getTime() - formed + mc.getRenderTickCounter().getTickDelta(true);
        return ticks < 0 ? -1 : ticks / 20;
    }

    /** The whole tool scaled round the hand. */
    private static final class Pulse implements LiquidModel.Deform {

        double k = 1;

        @Override
        public void apply(float x, float y, float z, float[] out) {
            out[0] = (float) (x * k);
            out[1] = (float) (y * k);
            out[2] = (float) (z * k);
        }

    }

}
