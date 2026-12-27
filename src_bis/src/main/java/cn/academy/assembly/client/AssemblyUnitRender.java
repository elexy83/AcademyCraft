package cn.academy.assembly.client;

import cn.academy.Resources;
import cn.academy.assembly.unit.TileAssemblyUnit;
import cn.academy.client.render.util.SmoothTexture;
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
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * Draws the Precision Assembly Unit (client only, see ASSEMBLY_UNIT.md): the bones of models/entity/assembly_unit.bin, with the
 * texture that Blender baked for them (tools/assembly), its arms and its hatch (AssemblyArms), and on its turntable what is being
 * made (AssemblyShape), from the bottom to the top, or what waits to be taken under its glass dome.
 */
public final class AssemblyUnitRender implements BlockEntityRenderer<TileAssemblyUnit> {

    /** The materials of tools/assembly/assembly_unit.py that aren't in the baked texture: its lights, what is written on it, its big
     *  screens, its glass (the game draws the screen of its console, and what its screens say, itself). The 8 before are baked. */
    private static final int BAKED = 8, LIGHT = 8, CYAN = 9, STATE = 10, DECAL = 11, SCREENS = 12, GLASS = 14, MATERIALS = 15;
    private static final float[][] WHITE = new float[MATERIALS][], LIT = new float[MATERIALS][3];

    static {
        java.util.Arrays.fill(WHITE, new float[] { 1, 1, 1 });
    }

    /** What its console says, in the order of STATES in tools/assembly/layout.py. */
    public static final int READY = 0, WORK = 1, DONE = 2, POWER = 3, FULL = 4;
    /** The color of its thin lights: all is well, look at it, danger. */
    private static final float[] BLUE = { 0.30f, 0.72f, 1 }, YELLOW = { 1, 0.80f, 0.26f }, RED = { 1, 0.27f, 0.23f };

    static final Identifier SOLID = AssemblyShape.SOLID, TEXTURE = Resources.getTexture("entities/assembly_unit"),
            DECALS = Resources.getTexture("entities/assembly_unit_decals");
    private static final RenderLayer BODY = RenderLayer.of("academy_assembly_unit", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 20, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    private static final RenderLayer MARKS = RenderLayer.of("academy_assembly_unit_decals", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 14, true, true, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_TRANSLUCENT_PROGRAM)
                    .texture(new RenderPhase.Texture(DECALS, true, true))
                    .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .writeMaskState(RenderPhase.COLOR_MASK)
                    .build(true));

    /** (Made again each time the resources are loaded.) */
    public AssemblyUnitRender(BlockEntityRendererFactory.Context ctx) {
        SmoothTexture.register(TEXTURE, DECALS);
    }

    /** The glass of its console, above the middle of it. */
    private static final float SCREEN = 0.0285f;

    /** What the machine looks like at a moment. */
    public static final class View {
        /** Ticks; the angle of its table (radians); its energy (0 to 1). */
        public float time, turn, level = 1;
        /** Ticks since it began to make something (-1: nothing), how many it takes. */
        public float progress = -1, duration = 1;
        /** What its console says; how open its dome is (0 to 1). */
        public int state = READY;
        public float dome;
        /** Who looks at it, in its space (its glass is brighter seen from the side). */
        public final Vector3f eye = new Vector3f(0, 1.6f, 4);
        /** What is being made, or what waits on the table; what the arm brings. */
        public ItemStack object = ItemStack.EMPTY;
        public List<ItemStack> components = List.of();
        @Nullable
        World world;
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
    public void render(TileAssemblyUnit t, float tick, MatrixStack ms, VertexConsumerProvider vcp, int light, int overlay) {
        InfoBlockMulti info = t.getBlockInfo();
        World w = t.getWorld();
        if (info == null || !info.isLoaded() || info.getSubID() != 0 || w == null) {
            return;
        }
        Camera cam = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d d = Vec3d.ofCenter(t.getPos()).add(0, 1, 0).subtract(cam.getPos());
        Vector3f look = cam.getHorizontalPlane();
        if (d.x * look.x() + d.y * look.y() + d.z * look.z() < -2.8) {
            return;   // all of it is behind (the game doesn't check it for what is bigger than its block)
        }
        View v = new View();
        v.time = w.getTime() % 24000 + tick;
        v.turn = MathHelper.lerp(tick, t.prevTurn, t.turn);
        v.level = (float) MathHelper.clamp(t.getEnergy() / t.getMaxEnergy(), 0, 1);
        v.object = t.getStack(TileAssemblyUnit.OUTPUT);
        v.state = t.isWorking() ? t.isStarving() ? POWER : WORK : t.isBlocked() ? FULL : !v.object.isEmpty() ? DONE : t.getEnergy() < 1 ? POWER : READY;
        v.dome = MathHelper.lerp(tick, t.prevDome, t.dome);
        TileAssemblyUnit.Job job = t.job();
        if (t.isWorking()) {
            v.duration = job.time();
            v.progress = Math.min(v.duration, t.progress + (t.isStarving() ? 0 : tick));
            v.object = job.making();
            v.components = job.parts();
        }
        v.world = w;
        float angle = angle(info.getDir());
        Vec3d o = cam.getPos().subtract(Vec3d.ofBottomCenter(t.getPos()));
        v.eye.set((float) o.x, (float) o.y, (float) o.z).rotateY(-angle * MathHelper.RADIANS_PER_DEGREE);
        ms.push();
        ms.translate(0.5, 0, 0.5);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
        draw(ms, vcp, WorldRenderer.getLightmapCoordinates(w, t.getPos().up()), v, d.lengthSquared() < 20 * 20, d.lengthSquared() < 44 * 44);
        ms.pop();
    }

    /** In the space of the machine. near: its details; marks: what is written on it. */
    public static void draw(MatrixStack ms, VertexConsumerProvider vcp, int light, View v, boolean near, boolean marks) {
        BoneModel model = BoneModel.get("assembly_unit");
        if (model == null) {
            return;
        }
        boolean working = v.progress >= 0, powered = v.state != POWER;
        AssemblyShape shape = v.object.isEmpty() ? null : AssemblyShape.of(v.object);
        float made = working ? AssemblyArms.made(v.progress, v.duration) : 1;
        shine(LIGHT, powered ? 1 : 0.34f, 0.92f, 0.975f, 1);
        shine(CYAN, powered ? 1 : 0.30f, 0.45f, 0.88f, 1);
        shine(SCREENS, powered ? 1 : 0.45f, 1, 1, 1);
        float[] tone = v.state == POWER ? RED : v.state == FULL ? YELLOW : BLUE;
        shine(STATE, v.state == POWER ? 0.68f + 0.32f * MathHelper.sin(v.time * 0.15f) : working ? 0.86f + 0.14f * MathHelper.sin(v.time * 0.25f) : 1,
                tone[0], tone[1], tone[2]);
        Vector3f head = AssemblyArms.head(v.progress, v.duration, shape);
        AssemblyArms.Pose grip = new AssemblyArms.Pose(), weld = new AssemblyArms.Pose();
        AssemblyArms.gripper(v.progress, v.duration, v.time, shape, v.components, grip);
        AssemblyArms.welder(v.progress, v.duration, v.time, shape, weld);
        AssemblyArms.Supply hatch = new AssemblyArms.Supply();
        AssemblyArms.supply(v.progress, v.duration, hatch);
        Matrix4f[] one = AssemblyArms.solve(1, grip.at, grip.aim, AssemblyArms.GRIP), two = AssemblyArms.solve(-1, weld.at, weld.aim, AssemblyArms.WELD);

        // the machine, then the second arm: the same bones again; the blades of its iris, two in each of them
        Matrix4f[][] bones = new Matrix4f[AssemblyArms.BLADES / 2][model.names.length];
        Matrix4f[] w = bones[0], again = bones[1];
        for (int i = 0; i < AssemblyArms.BLADES; ++i) {
            bones[i / 2][model.bone(i % 2 == 0 ? "blade" : "blade2")] = new Matrix4f().translation(0, AssemblyArms.HATCH, AssemblyArms.FOOT)
                    .rotateZ(2 * (float) Math.PI * i / AssemblyArms.BLADES).translate(AssemblyArms.PIVOT, 0, 0)
                    .rotateZ(AssemblyArms.CLOSED * MathHelper.RADIANS_PER_DEGREE * (1 - hatch.iris));
        }
        float shelf = MathHelper.lerp(hatch.out, AssemblyArms.IN, AssemblyArms.OUT), end = AssemblyArms.FOOT + AssemblyArms.DEEP;
        if (hatch.iris > 0.01f) {
            w[model.bone("tray")] = new Matrix4f().translation(0, AssemblyArms.SHELF, shelf);
            w[model.bone("rail")] = new Matrix4f().translation(0, AssemblyArms.SHELF - 0.011f, end).scale(1, 1, (shelf - 0.03f - end) / AssemblyArms.RAIL);
        }
        w[model.bone("base")] = new Matrix4f();
        if (v.level > 0.004f) {
            int g = model.bone("gauge");
            w[g] = new Matrix4f().translation(model.pivots[g]).scale(v.level, 1, 1);
        }
        w[model.bone("table")] = new Matrix4f().rotationY(v.turn);
        w[model.bone("bridge")] = new Matrix4f().translation(0, AssemblyArms.BRIDGE, head.y);
        w[model.bone("head")] = new Matrix4f().translation(head.x, AssemblyArms.BRIDGE, head.y);
        String[] segments = { "turret", "upper", "fore" };
        for (int i = 0; i < 3; ++i) {
            w[model.bone(segments[i])] = one[i];
            again[model.bone(segments[i])] = two[i];
        }
        w[model.bone("grip")] = one[3];
        w[model.bone("finger")] = new Matrix4f(one[3]).translate(grip.open, 0, 0);
        again[model.bone("finger")] = new Matrix4f(one[3]).rotateY((float) Math.PI).translate(grip.open, 0, 0);
        again[model.bone("weld")] = two[3];
        if (v.dome < 0.99f) {   // the two halves of its dome: they go down between the table and the shell
            int lid = model.bone("lid");
            float turn = 93 * MathHelper.RADIANS_PER_DEGREE * AssemblyArms.smooth(v.dome);
            w[lid] = new Matrix4f().translation(0, AssemblyArms.DOME, 0).rotateX(turn);
            again[lid] = new Matrix4f().translation(0, AssemblyArms.DOME, 0).rotateY((float) Math.PI).rotateX(turn);
        }

        VertexConsumer vc = vcp.getBuffer(BODY);
        for (Matrix4f[] m : bones) {
            model.draw(ms, m, vc, WHITE, k -> k < BAKED, true, near, light, OverlayTexture.DEFAULT_UV);
        }
        vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(SOLID));
        for (Matrix4f[] m : List.of(w, again)) {
            model.shine(ms, m, vc, LIT, k -> k >= LIGHT && k <= STATE, false, near);
        }
        model.shine(ms, w, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(DECALS)), LIT, k -> k == SCREENS, true, near);
        if (working && !v.components.isEmpty() && (hatch.shown >= 0 && hatch.iris > 0.01f || grip.held >= 0)) {
            int n = grip.held >= 0 ? grip.held : hatch.shown;
            AssemblyShape part = AssemblyArms.shape(v.components, n);
            ms.push();
            if (grip.held >= 0) {   // it hangs under the claws, its face toward the front
                ms.translate(grip.at.x, grip.at.y - AssemblyArms.hang(part), grip.at.z);
            } else {
                ms.translate(0, AssemblyArms.SHELF + 0.006f, shelf);
            }
            float size = AssemblyArms.size(part) * (grip.held >= 0 ? grip.left : 1);
            ms.scale(size, size, size);
            if (part != null) {
                part.draw(ms, vcp, light, 1, 0);
            } else {
                ms.translate(0, 0.5, 0);
                MinecraftClient.getInstance().getItemRenderer().renderItem(v.components.get(n % v.components.size()), ModelTransformationMode.FIXED,
                        light, OverlayTexture.DEFAULT_UV, ms, vcp, v.world, 0);
            }
            ms.pop();
        }
        if (!v.object.isEmpty()) {
            ms.push();
            ms.translate(0, AssemblyArms.TABLE, 0);
            ms.multiply(RotationAxis.POSITIVE_Y.rotation(v.turn));
            if (shape != null) {
                ms.scale(AssemblyArms.SIZE, AssemblyArms.SIZE, AssemblyArms.SIZE);
                float ghost = working ? AssemblyArms.smooth(v.progress / 10) * (0.85f + 0.15f * MathHelper.sin(v.time * 0.4f)) : 0;
                shape.draw(ms, vcp, light, made, ghost);
            } else if (made > 0) {   // something that isn't made of faces: as it is on the ground
                ms.translate(0, 0.30, 0);
                float size = 0.55f * Math.max(0.05f, made);
                ms.scale(size, size, size);
                MinecraftClient.getInstance().getItemRenderer().renderItem(v.object, ModelTransformationMode.FIXED, light,
                        OverlayTexture.DEFAULT_UV, ms, vcp, v.world, 0);
            }
            ms.pop();
        }
        screen(ms, vcp, v, working, made);
        if (marks) {
            model.draw(ms, w, vcp.getBuffer(MARKS), WHITE, k -> k == DECAL, true, near, light, OverlayTexture.DEFAULT_UV);
        }
        // a component just went in: a white flash there, the ring of light swells
        float flash = working && powered && grip.given >= 0 ? 1 - grip.given / 10 : 0;
        if (flash > 0) {
            ms.push();
            ms.translate(grip.at.x, 0, grip.at.z);
            spark(ms, vcp, grip.at.y - 0.02f, 0.045f * flash, v.time, 0.80f, 0.95f, 1, 0);
            ms.pop();
        }
        if (working && made > 0 && made < 1 && powered) {
            float top = AssemblyArms.top(shape, made);
            plane(ms, vcp, top, (shape == null ? 0.5f : shape.width) * AssemblyArms.SIZE / 2 + 0.05f + 0.035f * flash, v.time, flash);
            if (head.z > 0.5f) {
                ms.push();
                ms.translate(head.x, 0, head.y);
                beam(ms, vcp, AssemblyArms.BRIDGE - AssemblyArms.NOZZLE, top - 0.02f, 0.0045f, v.time);
                spark(ms, vcp, top - 0.01f, 0.018f, v.time, 0.55f, 0.95f, 1, 0);
                ms.pop();
            }
        }
        if (weld.heat > 0.2f && powered) {
            ms.push();
            ms.translate(weld.at.x, 0, weld.at.z);
            spark(ms, vcp, weld.at.y, 0.022f * weld.heat, v.time, 1, 0.62f, 0.25f, 5);
            ms.pop();
        }
        vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(SOLID));
        for (Matrix4f[] m : List.of(w, again)) {
            glass(ms, vc, model, m, v.eye, light);
        }
    }

    private static void shine(int material, float k, float r, float g, float b) {
        LIT[material][0] = r * k;
        LIT[material][1] = g * k;
        LIT[material][2] = b * k;
    }

    private static void corner(MatrixStack.Entry en, VertexConsumer vc, double x, double y, double z, float r, float g, float b, float a) {
        vc.vertex(en, (float) x, (float) y, (float) z).color(r, g, b, a).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

    /** The console (its picture is 768 x 384): its drawing, what it says in a corner, how far the work is; the big screen on the right
     *  says it too. */
    private static void screen(MatrixStack ms, VertexConsumerProvider vcp, View v, boolean working, float made) {
        ms.push();
        ms.translate(0, 0.965, 1.160);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(40));
        MatrixStack.Entry en = ms.peek();
        float k = v.state == POWER ? 0.45f : 1;
        int x0 = 496, y0 = 308, x1 = x0 + 256, y1 = y0 + 64;   // STATE_AT in tools/assembly/layout.py
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(DECALS));
        pane(en, vc, 0, 0, 768, y0, 0, 0, k);
        pane(en, vc, 0, y0, x0, y1, 0, y0, k);
        pane(en, vc, x1, y0, 768, y1, x1, y0, k);
        pane(en, vc, 0, y1, 768, 384, 0, y1, k);
        float alarm = v.state == POWER || v.state == FULL ? 0.75f + 0.25f * MathHelper.sin(v.time * 0.15f) : 1;
        pane(en, vc, x0, y0, x1, y1, 768, 64 * v.state, alarm);
        if (working) {
            vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(SOLID));
            bar(en, vc, x0 + 3, x1 - 3, 299, 304, 0.0016f, 0.15f, 0.16f, 0.36f);
            bar(en, vc, x0 + 3, x0 + 3 + (x1 - x0 - 6) * Math.max(0.01f, made), 299, 304, 0.0032f, 0.45f * k, 0.88f * k, k);
        }
        ms.pop();
        // the other screen (384 x 492): its plane becomes the one of the console, its pixels too
        ms.push();
        ms.translate(1.205, 1.86, -1.06);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-24));
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(84));
        float size = 0.524f / 384 / (0.76f / 768);
        ms.scale(size, size, size);
        ms.translate(0, 0.0035 - SCREEN, 0);
        int left = 384 + 64 - 192, top = 192 + 414 - 246;   // STATE_TOO in tools/assembly/layout.py
        pane(ms.peek(), vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(DECALS)), left, top, left + 256, top + 64, 768, 64 * v.state, alarm);
        ms.pop();
    }

    /** A point of the screen, from its pixels. */
    private static float across(float x) {
        return (x / 768 - 0.5f) * 0.76f;
    }

    private static float down(float y) {
        return (y / 384 - 0.5f) * 0.38f;
    }

    /** A rectangle of the screen, in pixels, with what the texture has at (u, v). */
    private static void pane(MatrixStack.Entry en, VertexConsumer vc, int x0, int y0, int x1, int y1, int u, int v, float k) {
        int[][] c = { { x0, y0 }, { x0, y1 }, { x1, y1 }, { x1, y0 } };
        for (int[] p : c) {
            vc.vertex(en, across(p[0]), SCREEN, down(p[1])).color(k, k, k, 1f).texture((u + p[0] - x0) / 1024f, (v + p[1] - y0) / 1280f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
        }
    }

    private static void bar(MatrixStack.Entry en, VertexConsumer vc, float x0, float x1, float y0, float y1, float above, float r, float g, float b) {
        corner(en, vc, across(x0), SCREEN + above, down(y0), r, g, b, 1);
        corner(en, vc, across(x0), SCREEN + above, down(y1), r, g, b, 1);
        corner(en, vc, across(x1), SCREEN + above, down(y1), r, g, b, 1);
        corner(en, vc, across(x1), SCREEN + above, down(y0), r, g, b, 1);
    }

    /** What is made of glass, the dome and the claws: clear, brighter where it is seen from the side. */
    private static void glass(MatrixStack ms, VertexConsumer vc, BoneModel model, Matrix4f[] w, Vector3f eye, int light) {
        MatrixStack.Entry en = ms.peek();
        Vector3f p = new Vector3f(), n = new Vector3f(), look = new Vector3f();
        for (BoneModel.Part part : model.parts) {
            Matrix4f m = w[part.bone()];
            if (part.material() != GLASS || m == null) {
                continue;
            }
            float[] v = part.vertices();
            for (int k = 0; k < v.length; k += BoneModel.STRIDE) {
                m.transformPosition(p.set(v[k], v[k + 1], v[k + 2]));
                m.transformDirection(n.set(v[k + 3], v[k + 4], v[k + 5]));
                float side = 1 - Math.abs(look.set(eye).sub(p).normalize().dot(n));
                vc.vertex(en, p.x, p.y, p.z).color(0.70f, 0.92f, 1, 0.07f + 0.60f * side * side * side).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(en, 0, 1, 0);
            }
        }
    }

    /** The light at the height where it is being built. */
    private static void plane(MatrixStack ms, VertexConsumerProvider vcp, float y, float radius, float time, float flash) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID));
        MatrixStack.Entry en = ms.peek();
        int n = 40;
        for (int i = 0; i < n; ++i) {
            double p = 2 * Math.PI * i / n, q = 2 * Math.PI * (i + 1) / n;
            double ps = Math.sin(p), pc = Math.cos(p), qs = Math.sin(q), qc = Math.cos(q);
            // a bright ring, and inside a light that turns
            for (int k = 0; k < 2; ++k) {
                double r0 = k == 0 ? radius - 0.006 : 0.02, r1 = k == 0 ? radius : radius - 0.006;
                float a = k == 0 ? Math.min(1, 0.85f + 0.15f * flash) : 0.05f + 0.30f * flash + 0.22f * (float) Math.pow(0.5 + 0.5 * Math.cos(p - time * 0.12), 6),
                        in = k == 0 ? a : 0.02f;
                corner(en, vc, ps * r1, y, pc * r1, 0.45f, 0.92f, 1, a);
                corner(en, vc, qs * r1, y, qc * r1, 0.45f, 0.92f, 1, a);
                corner(en, vc, qs * r0, y, qc * r0, 0.45f, 0.92f, 1, in);
                corner(en, vc, ps * r0, y, pc * r0, 0.45f, 0.92f, 1, in);
            }
        }
    }

    /** A thin vertical ray. */
    private static void beam(MatrixStack ms, VertexConsumerProvider vcp, float from, float to, float radius, float time) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID));
        MatrixStack.Entry en = ms.peek();
        for (int layer = 0; layer < 2; ++layer) {
            float r = radius * (layer == 0 ? 1 : 2.8f) * (1 + 0.2f * MathHelper.sin(time * 4)), a = layer == 0 ? 0.95f : 0.30f, white = layer == 0 ? 0.90f : 0.40f;
            for (int i = 0; i < 4; ++i) {
                double p = Math.PI / 2 * i, q = p + Math.PI / 2;
                corner(en, vc, Math.cos(p) * r, from, Math.sin(p) * r, white, 0.95f, 1, a);
                corner(en, vc, Math.cos(q) * r, from, Math.sin(q) * r, white, 0.95f, 1, a);
                corner(en, vc, Math.cos(q) * r, to, Math.sin(q) * r, white, 0.95f, 1, a);
                corner(en, vc, Math.cos(p) * r, to, Math.sin(p) * r, white, 0.95f, 1, a);
            }
        }
    }

    /** A point of heat: a white dot, a little of its color around, which flickers; sparks of that color fall from it. */
    private static void spark(MatrixStack ms, VertexConsumerProvider vcp, float y, float size, float time, float r, float g, float b, int sparks) {
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID));
        MatrixStack.Entry en = ms.peek();
        for (int i = 0; i < sparks; ++i) {
            float t = time * 0.13f + 0.37f * i, phase = t - MathHelper.floor(t);
            double turn = 2 * Math.PI * hash(i * 31 + MathHelper.floor(t)), out = 0.10 * phase, fall = 0.16 * phase * phase;
            double x0 = Math.cos(turn) * out, z0 = Math.sin(turn) * out, back = Math.max(0, phase - 0.12f);
            double x1 = Math.cos(turn) * 0.10 * back, z1 = Math.sin(turn) * 0.10 * back, y1 = y - 0.16 * back * back;
            float a = 1 - phase, w = 0.0022f;
            for (int e = 0; e < 2; ++e) {   // a short line, two thin crossed faces
                double dx = e == 0 ? w : 0, dz = e == 0 ? 0 : w;
                corner(en, vc, x1 - dx, y1, z1 - dz, 1, 0.45f + 0.35f * a, 0.15f, a);
                corner(en, vc, x1 + dx, y1, z1 + dz, 1, 0.45f + 0.35f * a, 0.15f, a);
                corner(en, vc, x0 + dx, y - fall, z0 + dz, 1, 0.80f, 0.45f, a);
                corner(en, vc, x0 - dx, y - fall, z0 - dz, 1, 0.80f, 0.45f, a);
            }
        }
        float flicker = 0.8f + 0.2f * MathHelper.sin(time * 7.3f) * MathHelper.sin(time * 3.1f);
        for (int layer = 0; layer < 2; ++layer) {
            double s = size * flicker * (layer == 0 ? 0.5 : 1.15), h = s;
            float a = layer == 0 ? 1 : 0.40f, k = layer == 0 ? 0.92f : 0.15f;
            float cr = MathHelper.lerp(k, r, 1), cg = MathHelper.lerp(k, g, 1), cb = MathHelper.lerp(k, b, 1);
            for (int i = 0; i < 4; ++i) {
                double p = Math.PI / 2 * i + time * 0.3, q = p + Math.PI / 2;
                for (int e = -1; e <= 1; e += 2) {
                    corner(en, vc, 0, y + e * h, 0, cr, cg, cb, a);
                    corner(en, vc, Math.cos(p) * s, y, Math.sin(p) * s, cr, cg, cb, a);
                    corner(en, vc, Math.cos(q) * s, y, Math.sin(q) * s, cr, cg, cb, a);
                    corner(en, vc, Math.cos(q) * s, y, Math.sin(q) * s, cr, cg, cb, a);
                }
            }
        }
    }

    private static float hash(int i) {
        double s = Math.sin(i * 12.9898 + 4.1) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    /** It is bigger than its block. */
    @Override
    public boolean rendersOutsideBoundingBox(TileAssemblyUnit t) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

}
