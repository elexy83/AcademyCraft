package cn.academy.cyborg.client;

import cn.academy.Resources;
import cn.academy.client.render.util.SmoothTexture;
import cn.academy.cyborg.CyborgSlot;
import cn.academy.cyborg.unit.TileTherapyUnit;
import cn.academy.enemy.client.BoneModel;
import cn.lambdalib2.multiblock.InfoBlockMulti;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;

import java.util.Arrays;

/**
 * Draws the Cyborg Therapy Unit (client only, see CYBORG.md): the bones of models/entity/therapy_unit.bin and its baked texture (made
 * by tools/cyborg/unit.py after MACHINE_DESIGN.md: its octagonal plinth, the dark ring of its lamps held by the neck bent over the
 * patient, the user's choice B of 2026-12-15 restyled as A of 2026-12-22), its scanner, its four arms (UnitArms), the glass of their
 * lenses, the part that one of them holds; on its two screens what changes (pictures of tools/cyborg/unit_decals.py, where they
 * are: unit_layout.py): on the chart the part operated lights and its name is written, on the monitor a cursor sweeps the heart,
 * a bar says how far the operation is and a plate what the machine does.
 */
public final class TherapyUnitRender implements BlockEntityRenderer<TileTherapyUnit> {

    /** The materials of tools/cyborg/unit.py that aren't in the baked texture: its lights, what is written on it, its screens, the
     *  glass of its lenses. */
    private static final int BAKED = 7, LIGHT = 7, CYAN = 8, STATE = 9, DECAL = 10, SCREENS = 11, GLASS = 12, MATERIALS = 13;
    private static final float[][] WHITE = new float[MATERIALS][], LIT = new float[MATERIALS][3];

    static {
        Arrays.fill(WHITE, new float[] { 1, 1, 1 });
    }

    /** What its monitor says, in the order of STATES in tools/cyborg/unit_layout.py. */
    public static final int STANDBY = 0, INSTALL = 1, REMOVE = 2, POWER = 3;
    /** The color of its thin lights: all is well, look at it, danger. */
    private static final float[] BLUE = { 0.30f, 0.72f, 1 }, YELLOW = { 1, 0.80f, 0.26f }, RED = { 1, 0.27f, 0.23f };
    private static final String[] TOOLS = { "tool_hand", "tool_saw", "tool_drill", "tool_laser" };

    static final Identifier TEXTURE = Resources.getTexture("entities/therapy_unit"), DECALS = Resources.getTexture("entities/therapy_unit_decals");
    private static final RenderLayer BODY = RenderLayer.of("academy_therapy_unit", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 20, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    private static final RenderLayer MARKS = RenderLayer.of("academy_therapy_unit_decals", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 14, true, true, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_TRANSLUCENT_PROGRAM)
                    .texture(new RenderPhase.Texture(DECALS, true, true))
                    .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .writeMaskState(RenderPhase.COLOR_MASK)
                    .build(true));

    /** Its screens (tools/cyborg/unit.py: WING): the middle of the one on the side +x (the other is its mirror), how much it turns
     *  outward and leans down (degrees), its half sizes. Their pictures are 384 x 492 pixels. */
    private static final float WING_X = 0.52f, WING_Y = 2.33f, WING_Z = -1.02f, WING_YAW = 18, WING_PITCH = 10, WING_W = 0.200f, WING_H = 0.256f;
    /** Over their pictures, from tools/cyborg/unit_layout.py (pixels; the texture of the decals is 1024 x 1024): where each part lights
     *  on the chart, in the order of CyborgSlot, and where that light is in the texture; where its name is written (its pictures
     *  336 x 36 at (0, 500 + 36 * slot)); on the monitor, where the state is (pictures 256 x 64 at (768, 64 * state)), the bar, the
     *  line of the heart. */
    private static final int[][] HIGHLIGHT_AT = { { 124, 76, 176, 108 }, { 130, 100, 146, 116 }, { 154, 100, 170, 116 }, { 152, 166, 188, 202 },
            { 104, 140, 196, 272 }, { 52, 70, 248, 436 }, { 288, 158, 336, 364 }, { 64, 142, 112, 306 }, { 188, 142, 236, 306 }, { 106, 262, 194, 434 } };
    private static final int[][] HIGHLIGHT = { { 912, 500 }, { 912, 540 }, { 936, 540 }, { 968, 540 }, { 548, 500 }, { 344, 500 }, { 856, 500 },
            { 648, 500 }, { 704, 500 }, { 760, 500 } };
    private static final int[] NAME_AT = { 24, 446, 360, 482 }, STATE_AT = { 64, 412 }, BAR_AT = { 24, 368, 360, 384 }, SWEEP_AT = { 24, 64, 360, 176 };
    /** How far above the picture of a screen what the game draws over it is, then what is drawn over that. */
    private static final float OVER = 0.0030f, OVER2 = 0.0042f;

    /** (Made again each time the resources are loaded.) */
    public TherapyUnitRender(BlockEntityRendererFactory.Context ctx) {
        SmoothTexture.register(TEXTURE, DECALS);
    }

    /** The angle of the machine around the vertical axis (degrees): its model has its front toward +z. */
    static float angle(Direction front) {
        return switch (front) {
            case NORTH -> 180;
            case WEST -> -90;
            case EAST -> 90;
            default -> 0;
        };
    }

    @Override
    public void render(TileTherapyUnit t, float tick, MatrixStack ms, VertexConsumerProvider vcp, int light, int overlay) {
        InfoBlockMulti info = t.getBlockInfo();
        World w = t.getWorld();
        if (info == null || !info.isLoaded() || info.getSubID() != 0 || w == null) {
            return;
        }
        Camera cam = MinecraftClient.getInstance().gameRenderer.getCamera();
        double far = cam.getPos().squaredDistanceTo(Vec3d.ofCenter(t.getPos()));
        ms.push();
        ms.translate(0.5, 0, 0.5);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle(info.getDir())));
        ItemStack held = !t.isWorking() ? ItemStack.EMPTY : t.removing != t.progress < TileTherapyUnit.SWAP ? t.getStack(TileTherapyUnit.TRAY) :
                ItemStack.EMPTY;
        draw(ms, vcp, WorldRenderer.getLightmapCoordinates(w, t.getPos().up()), t.slot, t.mirrored, t.removing, t.isWorking() ? t.progress + tick : -1,
                w.getTime() % 24000 + tick, t.isWorking() || t.getEnergy() >= TileTherapyUnit.COST, far < 20 * 20, far < 44 * 44, held, w);
        ms.pop();
    }

    /** In the space of the machine. progress: ticks since the operation began (-1: none); removing: it takes a part out; on: it has
     *  enough energy; near: its details; marks: what is written on it. */
    static void draw(MatrixStack ms, VertexConsumerProvider vcp, int light, CyborgSlot slot, boolean mirrored, boolean removing, float progress,
                     float time, boolean on, boolean near, boolean marks, ItemStack held, World world) {
        BoneModel model = BoneModel.get("therapy_unit");
        if (model == null) {
            return;
        }
        boolean working = progress >= 0;
        int state = working ? removing ? REMOVE : INSTALL : on ? STANDBY : POWER;
        shine(LIGHT, on ? 1 : 0.30f, 0.92f, 0.975f, 1);
        shine(CYAN, on ? working ? 0.88f + 0.12f * MathHelper.sin(time * 0.35f) : 1 : 0.28f, 0.45f, 0.88f, 1);
        shine(SCREENS, on ? 1 : 0.45f, 1, 1, 1);
        float[] tone = state == POWER ? RED : state == REMOVE ? YELLOW : BLUE;
        shine(STATE, state == POWER ? 0.68f + 0.32f * MathHelper.sin(time * 0.15f) : working ? 0.86f + 0.14f * MathHelper.sin(time * 0.25f) : 1,
                tone[0], tone[1], tone[2]);

        Matrix4f[] w = new Matrix4f[model.names.length];
        float scan = UnitArms.scanner(slot, progress, time);
        w[model.bone("base")] = new Matrix4f();
        w[model.bone("scan")] = new Matrix4f().translation(0, scan, 0);
        bones(ms, vcp, model, w, near, marks, light);
        UnitArms.Pose pose = new UnitArms.Pose();
        for (int i = 0; i < UnitArms.COUNT; ++i) {
            UnitArms.pose(i, slot, mirrored, progress, time, pose);
            Matrix4f[] m = UnitArms.solve(i, pose.at, pose.aim);
            int tool = UnitArms.tool(i, mirrored);
            Arrays.fill(w, null);
            w[model.bone("turret")] = m[0];
            w[model.bone("upper")] = m[1];
            w[model.bone("fore")] = m[2];
            // the arms change their tools when an operation begins
            float size = working && progress < 10 ? Math.max(0.02f, Math.abs(1 - progress / 5)) : 1;
            Matrix4f end = new Matrix4f(m[3]).scale(size);
            w[model.bone(TOOLS[tool])] = end;
            float spin = working ? time * 2.3f : 0;
            if (tool == UnitArms.SAW) {
                w[model.bone("disc")] = new Matrix4f(end).translate(0, 0.22f, 0).rotateX(spin).translate(0, -0.22f, 0);
            } else if (tool == UnitArms.DRILL) {
                w[model.bone("bit")] = new Matrix4f(end).rotateY(spin);
            }
            bones(ms, vcp, model, w, near, false, light);
            if (tool == UnitArms.HAND && !held.isEmpty()) {
                ms.push();
                ms.multiplyPositionMatrix(m[3]);
                ms.translate(0, 0.30, 0);
                ms.scale(0.62f, 0.62f, 0.62f);
                MinecraftClient.getInstance().getItemRenderer().renderItem(held, ModelTransformationMode.FIXED, light,
                        OverlayTexture.DEFAULT_UV, ms, vcp, world, 0);
                ms.pop();
            }
            if (tool == UnitArms.LASER && pose.contact > 0.3f) {
                ms.push();
                ms.multiplyPositionMatrix(m[3]);
                beam(ms, vcp, 0.23f, 0.43f, 0.006f * pose.contact, time);
                ms.pop();
            }
        }
        screens(ms, vcp, slot, state, progress, time, on);
        if (working && progress < 26) {
            curtain(ms, vcp, scan, 0.30f * UnitArms.smooth(progress / 4) * (1 - UnitArms.smooth((progress - 20) / 6)));
        }
    }

    private static void shine(int material, float k, float r, float g, float b) {
        LIT[material][0] = r * k;
        LIT[material][1] = g * k;
        LIT[material][2] = b * k;
    }

    /** The bones at w: baked, their lights, the pictures of the screens, their glass; marks: what is written on them. */
    private static void bones(MatrixStack ms, VertexConsumerProvider vcp, BoneModel model, Matrix4f[] w, boolean near, boolean marks, int light) {
        model.draw(ms, w, vcp.getBuffer(BODY), WHITE, k -> k < BAKED, true, near, light, OverlayTexture.DEFAULT_UV);
        model.shine(ms, w, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(CyborgPartsRender.SOLID)), LIT, k -> k >= LIGHT && k <= STATE, false, near);
        model.shine(ms, w, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(DECALS)), LIT, k -> k == SCREENS, true, near);
        if (marks) {
            model.draw(ms, w, vcp.getBuffer(MARKS), WHITE, k -> k == DECAL, true, near, light, OverlayTexture.DEFAULT_UV);
        }
        glass(ms, vcp, model, w, near, light);
    }

    /** The glass of its lenses (the camera under its ring, one on each tool): clear, a little blue, over the black under it. */
    private static void glass(MatrixStack ms, VertexConsumerProvider vcp, BoneModel model, Matrix4f[] w, boolean near, int light) {
        VertexConsumer vc = null;
        for (BoneModel.Part part : model.parts) {
            if (part.material() != GLASS || w[part.bone()] == null || part.detail() && !near) {
                continue;
            }
            if (vc == null) {
                vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(CyborgPartsRender.SOLID));
            }
            float[] v = part.vertices();
            ms.push();
            ms.multiplyPositionMatrix(w[part.bone()]);
            MatrixStack.Entry en = ms.peek();
            for (int k = 0; k < v.length; k += BoneModel.STRIDE) {
                vc.vertex(en, v[k], v[k + 1], v[k + 2]).color(0.72f, 0.88f, 1, 0.45f).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV)
                        .light(light).normal(en, v[k + 3], v[k + 4], v[k + 5]);
            }
            ms.pop();
        }
    }

    // ---- Its screens

    /** On the chart (side -x), the part operated lights, its name under it; on the monitor (side +x), a cursor sweeps the line of the
     *  heart, the bar fills, the plate says what the machine does. */
    private static void screens(MatrixStack ms, VertexConsumerProvider vcp, CyborgSlot slot, int state, float progress, float time, boolean on) {
        boolean working = progress >= 0;
        float k = on ? 1 : 0.45f;
        if (working) {
            enter(ms, -1);
            MatrixStack.Entry en = ms.peek();
            int i = slot.ordinal();
            int[] at = HIGHLIGHT_AT[i], from = HIGHLIGHT[i];
            pane(en, vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(DECALS)), at[0], at[1], at[2], at[3], from[0], from[1], k,
                    0.70f + 0.30f * MathHelper.sin(time * 0.3f), OVER);
            pane(en, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(DECALS)), NAME_AT[0], NAME_AT[1], NAME_AT[2], NAME_AT[3], 0, 500 + 36 * i, k, 1, OVER);
            ms.pop();
        }
        enter(ms, 1);
        MatrixStack.Entry en = ms.peek();
        float alarm = state == POWER ? 0.75f + 0.25f * MathHelper.sin(time * 0.15f) : 1;
        pane(en, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(DECALS)), STATE_AT[0], STATE_AT[1], STATE_AT[0] + 256, STATE_AT[1] + 64, 768, 64 * state,
                k * alarm, 1, OVER);
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(CyborgPartsRender.SOLID));
        if (on) {   // the cursor that sweeps the line of the heart, a little dark before it
            float x0 = SWEEP_AT[0] + 1, x1 = SWEEP_AT[2] - 1, x = x0 + (time * 2.6f) % (x1 - x0);
            bar(en, vc, x, Math.min(x1, x + 12), SWEEP_AT[1] + 1, SWEEP_AT[3] - 1, OVER, 17 / 255f, 15 / 255f, 50 / 255f);
            bar(en, vc, Math.max(x0, x - 2.5f), x, SWEEP_AT[1] + 1, SWEEP_AT[3] - 1, OVER2, 0.62f, 0.95f, 1);
        }
        if (working) {   // how far the operation is
            float made = MathHelper.clamp(progress / TileTherapyUnit.DURATION, 0.01f, 1);
            bar(en, vc, BAR_AT[0] + 2, BAR_AT[0] + 2 + (BAR_AT[2] - BAR_AT[0] - 4) * made, BAR_AT[1] + 2, BAR_AT[3] - 2, OVER, 0.45f * k, 0.88f * k, k);
        }
        ms.pop();
    }

    /** Into the plane of a screen (side: -1 the chart, 1 the monitor): x to its right, y up, z out of it. */
    private static void enter(MatrixStack ms, int side) {
        ms.push();
        ms.translate(side * WING_X, WING_Y, WING_Z);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * WING_YAW));
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(WING_PITCH));
    }

    /** A point of a screen, from its pixels. */
    private static float across(float x) {
        return (x / 384 - 0.5f) * 2 * WING_W;
    }

    private static float down(float y) {
        return (0.5f - y / 492) * 2 * WING_H;
    }

    /** A rectangle of a screen (its pixels), with what the texture of the decals has at (u, v). */
    private static void pane(MatrixStack.Entry en, VertexConsumer vc, int x0, int y0, int x1, int y1, int u, int v, float k, float alpha, float above) {
        int[][] c = { { x0, y0 }, { x0, y1 }, { x1, y1 }, { x1, y0 } };
        for (int[] p : c) {
            vc.vertex(en, across(p[0]), down(p[1]), above).color(k, k, k, alpha).texture((u + p[0] - x0) / 1024f, (v + p[1] - y0) / 1024f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
        }
    }

    private static void bar(MatrixStack.Entry en, VertexConsumer vc, float x0, float x1, float y0, float y1, float above, float r, float g, float b) {
        corner(en, vc, across(x0), down(y0), above, r, g, b, 1);
        corner(en, vc, across(x0), down(y1), above, r, g, b, 1);
        corner(en, vc, across(x1), down(y1), above, r, g, b, 1);
        corner(en, vc, across(x1), down(y0), above, r, g, b, 1);
    }

    private static void corner(MatrixStack.Entry en, VertexConsumer vc, double x, double y, double z, float r, float g, float b, float a) {
        vc.vertex(en, (float) x, (float) y, (float) z).color(r, g, b, a).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

    // ---- Its lights

    /** The light of the scanner across him. */
    private static void curtain(MatrixStack ms, VertexConsumerProvider vcp, float y, float alpha) {
        if (alpha <= 0.01f) {
            return;
        }
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(CyborgPartsRender.SOLID));
        MatrixStack.Entry en = ms.peek();
        int n = 32;
        for (int i = 0; i < n; ++i) {
            double p = 2 * Math.PI * i / n, q = 2 * Math.PI * (i + 1) / n;
            corner(en, vc, Math.sin(p) * 0.72, y, Math.cos(p) * 0.72, 0.45f, 0.92f, 1, alpha);
            corner(en, vc, Math.sin(q) * 0.72, y, Math.cos(q) * 0.72, 0.45f, 0.92f, 1, alpha);
            corner(en, vc, Math.sin(q) * 0.15, y, Math.cos(q) * 0.15, 0.45f, 0.92f, 1, alpha * 0.35f);
            corner(en, vc, Math.sin(p) * 0.15, y, Math.cos(p) * 0.15, 0.45f, 0.92f, 1, alpha * 0.35f);
        }
    }

    /** The laser of an arm, along its tool. */
    private static void beam(MatrixStack ms, VertexConsumerProvider vcp, float from, float to, float radius, float time) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(CyborgPartsRender.SOLID));
        MatrixStack.Entry en = ms.peek();
        for (int layer = 0; layer < 2; ++layer) {
            float r = radius * (layer == 0 ? 1 : 2.6f) * (1 + 0.2f * MathHelper.sin(time * 4)), a = layer == 0 ? 1 : 0.35f, white = layer == 0 ? 0.92f : 0.40f;
            for (int i = 0; i < 4; ++i) {
                double p = Math.PI / 2 * i, q = p + Math.PI / 2;
                corner(en, vc, Math.cos(p) * r, from, Math.sin(p) * r, white, 0.95f, 1, a);
                corner(en, vc, Math.cos(q) * r, from, Math.sin(q) * r, white, 0.95f, 1, a);
                corner(en, vc, Math.cos(q) * r, to, Math.sin(q) * r, white, 0.95f, 1, a);
                corner(en, vc, Math.cos(p) * r, to, Math.sin(p) * r, white, 0.95f, 1, a);
            }
        }
    }

    /** It is bigger than its block. */
    @Override
    public boolean rendersOutsideBoundingBox(TileTherapyUnit t) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

}
