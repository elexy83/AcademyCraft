package cn.academy.ability.vanilla.darkmatter.machine.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.darkmatter.machine.TileMatterFabricator;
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
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Arrays;

/**
 * Draws the matter fabricator (client only, 3x3x3, see DARK_MATTER.md): the model made with Blender, look A "the column"
 * chosen by the user on 2026-12-22 after the guide of the machines (MACHINE_DESIGN.md, family B: the vats of Academy City;
 * models/entity/matter_fabricator.bin, tools/darkmatter/fabricator.py), its shading baked in
 * textures/entities/matter_fabricator.png. A dark stepped drum, round like the base of the Exterior, with panels, vents and two
 * light covers; on it a steel flange with bolts and gussets; a column of glass full of a pale liquid, lit from below by a ring,
 * that rises with the charge, where a white pupa grows (the beetle to come) and beads of white matter rise; four steel tie rods
 * up to a round dark cap on its own flange, and in the cap a round hatch with an iris, which opens when the beetle comes out
 * (the pupa goes up and is gone, the liquid goes down); two rigid pipes and two cables that go into the cap from behind; on the
 * right of its front an indigo screen on an arm, where a bar shows the charge. What is written on it (its name plate, its
 * number, stickers, a scale on the glass) is in textures/entities/matter_fabricator_decals.png
 * (tools/darkmatter/fabricator_decals.py). A thin line of light around the drum and around the hatch tells its state
 * (TOARU_STYLE.md): red empty, yellow charging, blue full. The machine drawn by code is kept aside in
 * RenderMatterFabricatorV1.
 */
public final class RenderMatterFabricator implements BlockEntityRenderer<TileMatterFabricator> {

    static final Identifier TEXTURE = Resources.getTexture("entities/matter_fabricator"),
            DECALS = Resources.getTexture("entities/matter_fabricator_decals");
    /** White: the lights, the glass, the liquid and the beads take their color from their vertices. */
    static final Identifier SOLID = Resources.getTexture("entities/hsps_solid");
    private static final RenderLayer BODY = RenderLayer.of("academy_matter_fabricator", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1 << 20, true, false, RenderLayer.MultiPhaseParameters.builder()
                    .program(RenderPhase.ENTITY_CUTOUT_NONULL_PROGRAM)
                    .texture(new RenderPhase.Texture(TEXTURE, true, true))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true));
    /**
     * What is written on it and its wear: over what is under it, without hiding anything. MARKS after the glass (outside it),
     * INNER before the glass and the liquid (inside the glass, seen through them: the glass hides what is drawn after it).
     */
    private static final RenderLayer MARKS = marks("academy_matter_fabricator_decals"), INNER = marks("academy_matter_fabricator_residue");

    private static RenderLayer marks(String name) {
        return RenderLayer.of(name, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS, 1 << 12, true, true,
                RenderLayer.MultiPhaseParameters.builder()
                        .program(RenderPhase.ENTITY_TRANSLUCENT_PROGRAM)
                        .texture(new RenderPhase.Texture(DECALS, true, true))
                        .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                        .cull(RenderPhase.DISABLE_CULLING)
                        .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                        .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                        .writeMaskState(RenderPhase.COLOR_MASK)
                        .build(true));
    }

    // The materials of the model (MATERIALS in fabricator.py): the baked ones first; then its lights, its glass, its liquid, the
    // track of the charge on its screen, what is written on it, what is on the inside of its glass
    private static final int BAKED = 6, LIGHT = 6, CYAN = 7, STATE = 8, SCREEN = 9, GLASS = 10, LIQUID = 11, TRACK = 12, DECAL = 13,
            RESIDUE = 14, MATERIALS = 15;
    private static final float[][] WHITE = new float[MATERIALS][], LIT = new float[MATERIALS][3];

    static {
        Arrays.fill(WHITE, new float[] { 1, 1, 1 });
        color(LIGHT, 1, 0.92f, 0.975f, 1);
        color(CYAN, 1, 0.45f, 0.88f, 1);
        color(SCREEN, 1, 0.07f, 0.08f, 0.22f);
        color(TRACK, 1, 0.10f, 0.17f, 0.36f);
    }

    /** The line of its state: empty, charging, full. */
    private static final float[] RED = { 1, 0.24f, 0.2f }, YELLOW = { 1, 0.8f, 0.22f }, BLUE = { 0.3f, 0.72f, 1 };
    /**
     * As in fabricator.py: the bottom of the liquid and the top of the column; the middle of the pupa (full grown); the height of
     * the hatch and its iris (how far the axes of its blades are from its middle, how far they turn to close it, degrees).
     */
    private static final float LIQUID_Y = 0.66f, COLUMN_TOP = 2.28f, PUPA_Y = 1.30f, HATCH = 2.60f, PIVOT = 0.378f, CLOSED = 41;
    private static final int BLADES = 10;
    /** When the beetle comes out (ticks): the iris opens, stays open, closes; the liquid goes down. */
    private static final float OPEN = 8, STAY = 40, SHUT = 16, DRAIN = 30;

    /** (Made again each time the resources are loaded.) */
    public RenderMatterFabricator(BlockEntityRendererFactory.Context ctx) {
        SmoothTexture.register(TEXTURE, DECALS);
    }

    /** What the machine looks like at a moment. */
    public static final class View {
        /** Ticks; its charge (0 to 1); ticks since the last beetle came out of it (large: long ago). */
        public float time, charge, since = 1e6f;
        /** Who looks at it, in its space (its glass is brighter seen from the side). */
        public final Vector3f eye = new Vector3f(0, 1.6f, 5);
    }

    /** The angle of the machine around the vertical axis (degrees): its model has its front toward +z, toward who placed it. */
    static float angle(Direction front) {
        return switch (front) {
            case NORTH -> 180;
            case WEST -> -90;
            case EAST -> 90;
            default -> 0;
        };
    }

    @Override
    public void render(TileMatterFabricator t, float tick, MatrixStack ms, VertexConsumerProvider vcp, int light, int overlay) {
        InfoBlockMulti info = t.getBlockInfo();
        World w = t.getWorld();
        if (info == null || !info.isLoaded() || info.getSubID() != 0 || w == null) {
            return;
        }
        Camera cam = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d d = Vec3d.ofBottomCenter(t.getPos()).add(0, 1.4, 0).subtract(cam.getPos());
        Vector3f look = cam.getHorizontalPlane();
        if (d.x * look.x() + d.y * look.y() + d.z * look.z() < -2.6) {
            return;   // all of it is behind (the game doesn't check it for what is bigger than its block)
        }
        View v = new View();
        v.time = w.getTime() % 24000 + tick;
        v.charge = (float) MathHelper.clamp(t.getEnergy() / t.getMaxEnergy(), 0, 1);
        v.since = w.getTime() - t.released() + tick;
        float angle = angle(info.getDir());
        Vec3d o = cam.getPos().subtract(Vec3d.ofBottomCenter(t.getPos()));
        v.eye.set((float) o.x, (float) o.y, (float) o.z).rotateY(-angle * MathHelper.RADIANS_PER_DEGREE);
        ms.push();
        ms.translate(0.5, 0, 0.5);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
        draw(ms, vcp, WorldRenderer.getLightmapCoordinates(w, t.getPos().up()), v, d.lengthSquared() < 20 * 20);
        ms.pop();
    }

    /**
     * In the space of the machine (its feet at y = 0, its front toward +z). near: its details, the beads in its liquid, what is
     * written on it.
     */
    public static void draw(MatrixStack ms, VertexConsumerProvider vcp, int light, View v, boolean near) {
        BoneModel model = BoneModel.get("matter_fabricator");
        if (model == null) {
            return;
        }
        boolean empty = v.charge < 1e-3f, full = v.charge > 0.999f;
        // the beetle came out: the iris opens then closes, the liquid goes down, the pupa goes up toward the hatch and is gone
        float since = v.since, out = since >= 0 && since < OPEN ? smooth(since / OPEN) : -1;
        float iris = since < 0 ? 0 : since < OPEN ? smooth(since / OPEN) : since < OPEN + STAY ? 1 : 1 - smooth((since - OPEN - STAY) / SHUT);
        float level = 0.2f + 0.8f * v.charge;
        if (since >= 0 && since < DRAIN) {
            level = Math.max(level, 1 - 0.8f * smooth(since / DRAIN));
        }
        float top = LIQUID_Y + (COLUMN_TOP - LIQUID_Y) * level;

        // the machine, its liquid, its pupa, the charge on its screen; the blades of its iris, two in each set of bones
        Matrix4f[][] bones = new Matrix4f[BLADES / 2][model.names.length];
        Matrix4f[] w = bones[0];
        for (int i = 0; i < BLADES; ++i) {
            bones[i / 2][model.bone(i % 2 == 0 ? "blade" : "blade2")] = new Matrix4f().translation(0, HATCH, 0)
                    .rotateY(2 * MathHelper.PI * i / BLADES).translate(PIVOT, 0, 0).rotateY(CLOSED * MathHelper.RADIANS_PER_DEGREE * (1 - iris));
        }
        w[model.bone("base")] = new Matrix4f();
        int liquid = model.bone("liquid");
        w[liquid] = new Matrix4f().translation(model.pivots[liquid]).scale(1, level, 1);
        float size = 0, y = 0;
        if (out >= 0) {   // smaller and smaller, toward the hatch
            size = 1 - out;
            y = MathHelper.lerp(out, PUPA_Y, 2.2f);
        } else if (v.charge > 0.01f) {   // it grows with the charge, always under the surface; full, it throbs: ready to come out
            size = 0.3f + 0.7f * v.charge;
            y = Math.min(PUPA_Y, (LIQUID_Y + top) / 2) + 0.025f * size * MathHelper.sin(v.time * 0.05f);
            size *= 1 + (full ? 0.03f * (float) Math.pow(Math.max(0, MathHelper.sin(v.time * 0.3f)), 6) : 0);
        }
        if (size > 0.01f) {
            w[model.bone("pupa")] = new Matrix4f().translation(0, y, 0).rotateY(v.time * 0.012f).scale(size);
        }
        int gauge = model.bone("gauge");
        if (v.charge > 0.005f) {
            w[gauge] = new Matrix4f().translation(model.pivots[gauge]).scale(v.charge, 1, 1);
        }
        float[] tone = empty ? RED : full ? BLUE : YELLOW;
        color(STATE, empty ? 0.68f + 0.32f * MathHelper.sin(v.time * 0.15f) : full ? 1 : 0.86f + 0.14f * MathHelper.sin(v.time * 0.25f),
                tone[0], tone[1], tone[2]);

        VertexConsumer vc = vcp.getBuffer(BODY);
        for (Matrix4f[] m : bones) {
            model.draw(ms, m, vc, WHITE, k -> k < BAKED, true, near, light, OverlayTexture.DEFAULT_UV);
        }
        model.shine(ms, w, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(SOLID)), LIT, k -> k >= LIGHT && k <= SCREEN || k == TRACK, false, near);
        if (near && !empty) {   // (before the liquid: drawn after it, they would be hidden behind its surface)
            beads(ms, vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SOLID)), v.time, top, full ? 4 : 10);
        }
        glass(ms, vcp.getBuffer(RenderLayer.getEntityTranslucent(SOLID)), model, w, v.eye, light, LIQUID);
        if (near) {   // (on the inside of the glass: in front of the liquid, behind the glass)
            model.draw(ms, w, vcp.getBuffer(INNER), WHITE, k -> k == RESIDUE, true, true, light, OverlayTexture.DEFAULT_UV);
        }
        glass(ms, vcp.getBuffer(RenderLayer.getEntityTranslucent(SOLID)), model, w, v.eye, light, GLASS);
        if (near) {   // (after the glass: its scale is printed on the outside of it)
            model.draw(ms, w, vcp.getBuffer(MARKS), WHITE, k -> k == DECAL, true, true, light, OverlayTexture.DEFAULT_UV);
        }
    }

    private static void color(int material, float k, float r, float g, float b) {
        LIT[material][0] = r * k;
        LIT[material][1] = g * k;
        LIT[material][2] = b * k;
    }

    /**
     * Its glass (which: GLASS), clear, brighter where it is seen from the side; or its liquid (LIQUID), which glows a little,
     * deeper there too.
     */
    private static void glass(MatrixStack ms, VertexConsumer vc, BoneModel model, Matrix4f[] w, Vector3f eye, int light, int which) {
        MatrixStack.Entry en = ms.peek();
        Vector3f p = new Vector3f(), n = new Vector3f(), look = new Vector3f();
        for (BoneModel.Part part : model.parts) {
            Matrix4f m = w[part.bone()];
            boolean liquid = which == LIQUID;
            if (m == null || part.material() != which) {
                continue;
            }
            float[] v = part.vertices();
            for (int k = 0; k < v.length; k += BoneModel.STRIDE) {
                m.transformPosition(p.set(v[k], v[k + 1], v[k + 2]));
                m.transformDirection(n.set(v[k + 3], v[k + 4], v[k + 5])).normalize();
                float side = 1 - Math.abs(look.set(eye).sub(p).normalize().dot(n));
                if (liquid) {
                    vc.vertex(en, p.x, p.y, p.z).color(0.50f, 0.92f, 0.88f, 0.34f + 0.40f * side * side).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(en, 0, 1, 0);
                } else {
                    vc.vertex(en, p.x, p.y, p.z).color(0.70f, 0.92f, 1, 0.07f + 0.60f * side * side * side).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(en, 0, 1, 0);
                }
            }
        }
    }

    /** Small beads of white matter rising in the liquid, each time somewhere else. */
    private static void beads(MatrixStack ms, VertexConsumer vc, float time, float top, int n) {
        MatrixStack.Entry en = ms.peek();
        for (int i = 0; i < n; ++i) {
            float t = time * (0.010f + 0.006f * hash(i)) + hash(i + 7), phase = t - MathHelper.floor(t);
            int round = MathHelper.floor(t);
            double a = 2 * Math.PI * hash(i * 13 + round), r = 0.12 + 0.38 * hash(i * 29 + round);
            float y = LIQUID_Y + 0.06f + (top - LIQUID_Y - 0.1f) * phase;
            if (y > top - 0.04f) {
                continue;
            }
            double x = Math.cos(a) * r + 0.02 * Math.sin(time * 0.2 + i), z = Math.sin(a) * r;
            float s = 0.008f + 0.008f * hash(i + 3), alpha = 0.75f * Math.min(1, Math.min(phase * 6, (1 - phase) * 6));
            for (int q = 0; q < 4; ++q) {   // a small diamond
                double p0 = Math.PI / 2 * q, p1 = p0 + Math.PI / 2;
                for (int e = -1; e <= 1; e += 2) {
                    bead(en, vc, x, y + e * s * 1.3, z, alpha);
                    bead(en, vc, x + Math.cos(p0) * s, y, z + Math.sin(p0) * s, alpha);
                    bead(en, vc, x + Math.cos(p1) * s, y, z + Math.sin(p1) * s, alpha);
                    bead(en, vc, x + Math.cos(p1) * s, y, z + Math.sin(p1) * s, alpha);
                }
            }
        }
    }

    private static void bead(MatrixStack.Entry en, VertexConsumer vc, double x, double y, double z, float a) {
        vc.vertex(en, (float) x, (float) y, (float) z).color(0.92f, 0.98f, 1, a).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

    private static float smooth(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float hash(int i) {
        double s = Math.sin(i * 12.9898 + 4.1) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    /** It is bigger than its block. */
    @Override
    public boolean rendersOutsideBoundingBox(TileMatterFabricator t) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

}
