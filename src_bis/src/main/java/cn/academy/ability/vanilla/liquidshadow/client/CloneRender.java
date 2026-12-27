package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.ability.vanilla.liquidshadow.entity.CloneMoves;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * Draws a clone of liquid metal (client only) as a copy of its creator, the way Kouzaku Mitori's puppets are modelled
 * on herself: the player model of its creator (slim or wide like his skin), his skin turned into liquid metal
 * (MetalSkin: its details in shades of grey), a satin sheen added over it (LiquidMetal#SHEEN, by the normals in view
 * space). It walks like a player; its attacks are those of the animatic (CloneMoves, approved 2026-12-23): its right
 * forearm turns into liquid at the elbow (the arm cut there, the liquid going on from it), a whip lashing from the side
 * or over the head with a blade at its end, a lever ending in hammer B's head, a sling holding the javelin, with the
 * clips' white streaks (Flash: the whip's tip and the hammer's head flying, the burst of their blows). It rises
 * from a puddle when just made, melts into it when killed (the puddle stays: LSFxRender), wobbles like a liquid when
 * hit.
 */
public class CloneRender extends EntityRenderer<EntityLiquidClone> {

    /** The duration of the rising from the puddle. */
    public static final double FORM_TIME = 1.3;
    /** The intensity of the sheen. */
    private static final float SHEEN = 0.75f;
    static final double SLUMP_H = 1.8, MOUND_R = 0.62, MOUND_H = 0.07;
    /** The animatic's frame (x left, y back, z up) to the player model's (x left, y down, z back), and back. */
    private static final double[] C = { 1, 0, 0, 0, 0, -1, 0, 1, 0 }, CT = { 1, 0, 0, 0, 0, 1, 0, -1, 0 };

    private final PlayerEntityModel<EntityLiquidClone> wide, slim;
    private final LiquidModel.Pose pose = new LiquidModel.Pose();
    private final Stretch stretch = new Stretch();
    private final double[][] pts = new double[64][];
    /** The hammer a moment ago (the trail of its head); the trails' points. */
    private final CloneMoves.Figure past = new CloneMoves.Figure();
    private final double[][][] paths = new double[3][9][];

    public CloneRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        wide = new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER), false);
        slim = new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER_SLIM), true);
        shadowRadius = 0.5f;
    }

    /** The skin of its creator (from the list of players: even far away; else the default one of his id). */
    private static SkinTextures skinOf(EntityLiquidClone e) {
        UUID owner = e.getOwnerUuid();
        ClientPlayNetworkHandler net = MinecraftClient.getInstance().getNetworkHandler();
        PlayerListEntry entry = owner != null && net != null ? net.getPlayerListEntry(owner) : null;
        return entry != null ? entry.getSkinTextures() : DefaultSkinHelper.getSkinTextures(owner != null ? owner : e.getUuid());
    }

    @Override
    public Identifier getTexture(EntityLiquidClone e) {
        return MetalSkin.of(skinOf(e).texture());
    }

    @Override
    public void render(EntityLiquidClone e, float yaw, float pt, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        SkinTextures skin = skinOf(e);
        boolean slimArms = skin.model() == SkinTextures.Model.SLIM;
        PlayerEntityModel<EntityLiquidClone> model = slimArms ? slim : wide;
        Identifier metal = MetalSkin.of(skin.texture());
        LiquidMetal.refreshView();
        // rising from its puddle when just made, melting into it when killed
        double form = 1, melt = 0;
        long born = e.born();
        if (born > 0 && e.getWorld() != null) {
            form = MathHelper.clamp((e.getWorld().getTime() - born + pt) / 20.0 / FORM_TIME, 0, 1);
        }
        if (e.deathTime > 0) {
            melt = MathHelper.clamp((e.deathTime + pt) / 20.0, 0, 1);
        }
        // the attack under way (LSEffectsClient#cloneAttack): the clone faces where it began
        double since = GameTimer.getTime() - e.attackAt;
        boolean attacking = e.isAlive() && e.deathTime == 0 && form >= 1 && since >= 0 &&
                since < CloneMoves.duration(e.attackKind);
        ms.push();
        Matrix4f feet = new Matrix4f(ms.peek().getPositionMatrix());
        Matrix3f feetN = new Matrix3f(ms.peek().getNormalMatrix());
        Vector3f origin = feet.transformPosition(new Vector3f());
        // as a player is drawn (LivingEntityRenderer, PlayerEntityRenderer), without the fall of the dead
        float bodyYaw = attacking ? e.attackYaw : MathHelper.lerpAngleDegrees(pt, e.prevBodyYaw, e.bodyYaw);
        float headYaw = MathHelper.lerpAngleDegrees(pt, e.prevHeadYaw, e.headYaw);
        float netHead = MathHelper.clamp(MathHelper.wrapDegrees(headYaw - bodyYaw), -75, 75);
        float pitch = MathHelper.lerp(pt, e.prevPitch, e.getPitch());
        float age = e.age + pt;
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f - bodyYaw));
        if (e.hurtTime > 0) { // a wobble, like a liquid
            float h = MathHelper.clamp((e.hurtTime - pt) / 10f, 0, 1);
            float a = 0.08f * h * MathHelper.sin((1 - h) * 26f);
            ms.scale(1 + a, 1 - a, 1 + a);
        }
        // the frame of the attacks' liquid: x right, y up, z back, from the feet
        Matrix4f local = new Matrix4f(ms.peek().getPositionMatrix());
        Matrix3f localN = new Matrix3f(ms.peek().getNormalMatrix());
        ms.scale(-1, -1, 1);
        ms.scale(0.9375f, 0.9375f, 0.9375f);
        ms.translate(0, -1.501f, 0);
        float speed = 0, limb = 0;
        if (e.isAlive() && !attacking) {
            speed = Math.min(1, e.limbAnimator.getSpeed(pt));
            limb = e.limbAnimator.getPos(pt);
        }
        model.child = false;
        model.riding = false;
        model.sneaking = false;
        model.handSwingProgress = 0;
        model.rightArm.xScale = model.rightArm.yScale = model.rightArm.zScale = 1; // the models are shared
        model.animateModel(e, limb, speed, pt);
        model.setAngles(e, limb, speed, age, netHead, pitch);
        CloneMoves.Figure fig = attacking ? figure(e, since, pt) : null;
        if (fig != null) {
            pose(model, fig);
        }
        model.hat.copyTransform(model.head);
        model.jacket.copyTransform(model.body);
        model.rightSleeve.copyTransform(model.rightArm);
        model.leftSleeve.copyTransform(model.leftArm);
        model.rightPants.copyTransform(model.rightLeg);
        model.leftPants.copyTransform(model.leftLeg);
        // the metal skin, then the sheen over it; the right forearm cut at the elbow while it is liquid
        Morph morph = new Morph(origin, form, melt);
        ElbowCut cut = fig != null && fig.cut ? elbowCut(ms, model, slimArms, morph) : null;
        morph.out = vcp.getBuffer(RenderLayer.getEntityTranslucent(metal));
        draw(model, ms, morph, cut, light, 0xFFEEF1F6);
        morph.out = new LiquidMetal.SheenConsumer(vcp.getBuffer(LiquidMetal.SHEEN), SHEEN);
        draw(model, ms, morph, cut, light, 0xFFFFFFFF);
        ms.pop();
        double dist = Math.sqrt(origin.lengthSquared());
        if (fig != null && fig.cut) {
            liquid(fig, local, localN, vcp, light, dist);
        }
        if (fig != null) {
            flashes(e, since, pt, local, vcp, eye(e, pt, origin, local));
        }
        // the puddle under it while it rises or melts
        double m = form < 1 ? 1 - form : melt;
        if (m > 0) {
            double r = 0.12 + 0.55 * LiquidMath.smoothstep(0, 0.8, m), h = 0.025 + 0.015 * m;
            VertexConsumer vc = vcp.getBuffer(LiquidMetal.LAYER_CULL);
            LiquidShapes.puddle(g -> LiquidMetal.draw(g, vc, feet, feetN, light, false, LiquidMetal.outlineWidth(dist)),
                    new double[] { 0, 0.002, 0 }, r, h, age / 20.0, 0.1);
        }
        super.render(e, yaw, pt, ms, vcp, light);
    }

    // ---- the attacks

    /** The clone at that moment of its attack (its target where it is now: the lash aims at it until it cracks). */
    private static CloneMoves.Figure figure(EntityLiquidClone e, double t, float pt) {
        CloneMoves.Figure f = e.figure;
        if (e.attackKind == CloneMoves.HAMMER) {
            CloneMoves.hammer(t, f);
            return f;
        }
        if (e.sling == null || e.sling.kind != e.attackKind) {
            e.sling = new CloneMoves.Sling(e.attackKind);
        }
        double[] target = targetPoint(e, pt);
        if (e.attackKind != CloneMoves.JAVELIN && t <= CloneMoves.T1) {
            e.sling.aim(target);
        }
        e.sling.figure(t, target, f);
        return f;
    }

    /**
     * Where the attack goes, in the animatic's frame: the belly (from the side) or the head (over it) on the side of
     * the target facing the clone, the javelin at its middle.
     */
    private static double[] targetPoint(EntityLiquidClone e, float pt) {
        Vec3d feet = e.getLerpedPos(pt);
        double yr = Math.toRadians(e.attackYaw);
        Vec3d fwd = new Vec3d(-Math.sin(yr), 0, Math.cos(yr)), left = new Vec3d(Math.cos(yr), 0, Math.sin(yr));
        Entity tg = e.attackTarget;
        Vec3d at;
        if (tg == null || tg.isRemoved()) {
            at = feet.add(fwd.multiply(3.4)).add(0, 1, 0);
        } else {
            Vec3d c = tg.getLerpedPos(pt);
            double h = tg.getHeight();
            Vec3d back = new Vec3d(feet.x - c.x, 0, feet.z - c.z);
            back = back.lengthSquared() < 1e-6 ? fwd.negate() : back.normalize();
            at = switch (e.attackKind) {
                case CloneMoves.SIDE -> c.add(back.multiply(0.15)).add(0, 0.51 * h, 0);
                case CloneMoves.OVER -> c.add(back.multiply(0.18)).add(0, 0.98 * h, 0);
                default -> c.add(0, 0.6 * h, 0);
            };
        }
        Vec3d rel = at.subtract(feet);
        return new double[] { rel.dotProduct(left), -rel.dotProduct(fwd), rel.y };
    }

    /** The parts of the model placed as the figure's (the head keeps its look). */
    private static void pose(PlayerEntityModel<?> m, CloneMoves.Figure f) {
        place(m.body, f.parts[CloneMoves.BODY], true);
        place(m.head, f.parts[CloneMoves.HEAD], false);
        place(m.rightArm, f.parts[CloneMoves.ARM_R], true);
        place(m.leftArm, f.parts[CloneMoves.ARM_L], true);
        place(m.rightLeg, f.parts[CloneMoves.LEG_R], true);
        place(m.leftLeg, f.parts[CloneMoves.LEG_L], true);
    }

    /**
     * A part placed by a rigid of the figure (rest pixels to the animatic's world): its turn brought into the model's
     * frame, its pivot where the rigid takes the rest one (the model's pixels, from the neck, y down).
     */
    private static void place(ModelPart part, CloneMoves.Rigid r, boolean angles) {
        double[] rm = CloneMoves.mul(CloneMoves.mul(C, r.r), CT);
        ModelTransform rest = part.getDefaultTransform();
        double[] rp = CloneMoves.apply(rm, new double[] { rest.pivotX, rest.pivotY - 24, rest.pivotZ });
        double[] ct = CloneMoves.apply(C, r.t);
        part.pivotX = (float) (rp[0] + ct[0] / CloneMoves.PX);
        part.pivotY = (float) (rp[1] + ct[1] / CloneMoves.PX + 24);
        part.pivotZ = (float) (rp[2] + ct[2] / CloneMoves.PX);
        if (angles) {
            part.pitch = (float) Math.atan2(rm[7], rm[8]);
            part.yaw = (float) Math.asin(MathHelper.clamp(-rm[6], -1, 1));
            part.roll = (float) Math.atan2(rm[3], rm[0]);
        }
    }

    /** The animatic's frame to the frame of the liquid (x right, y up, z back). */
    private static double[] local(double[] a) {
        return new double[] { -a[0], a[2], a[1] };
    }

    /** The liquid of the arm and what it holds. */
    private void liquid(CloneMoves.Figure f, Matrix4f local, Matrix3f localN, VertexConsumerProvider vcp, int light,
                        double dist) {
        VertexConsumer vc = vcp.getBuffer(LiquidMetal.LAYER_CULL);
        LiquidShapes.Sink sink = LiquidMetal.sink(vc, local, localN, light, LiquidMetal.outlineWidth(dist));
        for (int i = 0; i < f.n; ++i) {
            pts[i] = local(f.pts[i]);
        }
        LiquidShapes.tube(sink, pts, f.radius, f.n, new double[] { 0, 1, 0 });
        if (f.blade > 0) { // the whip's blade
            double g = f.blade;
            double[] hint = Math.abs(f.bladeDir[2]) < 0.95 ? new double[] { 0, 1, 0 } : new double[] { -1, 0, 0 };
            LiquidShapes.leaf(sink, local(f.bladeAt), local(f.bladeDir), 0.27 * g, 0.058 * g, 0.014 * g, hint);
        }
        if (f.javelin > 0) { // held by the sling's end closed round it
            double g = f.javelin;
            double[] d = f.javelinDir, at = f.javelinAt;
            double[] a = local(new double[] { at[0] - d[0] * 0.07, at[1] - d[1] * 0.07, at[2] - d[2] * 0.07 });
            double[] b = local(new double[] { at[0] + d[0] * 0.07, at[1] + d[1] * 0.07, at[2] + d[2] * 0.07 });
            LiquidShapes.chain(sink, a, b, new double[] { 0.030, 0.040, 0.030 }, 3);
            stretch.across = 0.6 + 0.4 * g;
            stretch.along = 0.15 + 0.85 * g;
            pose.set(local(at), local(d), new double[] { 0, 1, 0 }, 1);
            sink.model(LiquidModel.get(LiquidModel.JAVELIN), pose, stretch);
        }
        if (f.head > 0) { // hammer B's head where the liquid ends
            double k = f.head;
            double[] d = f.headDir;
            double[] o = { f.headAt[0] - d[0] * 1.36 * k, f.headAt[1] - d[1] * 1.36 * k, f.headAt[2] - d[2] * 1.36 * k };
            double[] u = CloneMoves.unit(new double[] { 0, -d[2], d[1] }); // X x d
            pose.set(local(o), local(d), local(u), k);
            sink.model(LiquidModel.get(LiquidModel.HAMMER_HEAD), pose, null);
        }
    }

    /** The eye in the frame of the liquid (from where the stack starts: the camera in the game). */
    private static double[] eye(EntityLiquidClone e, float pt, Vector3f origin, Matrix4f local) {
        Vec3d cam = MinecraftClient.getInstance().gameRenderer.getCamera().getPos(), feet = e.getLerpedPos(pt);
        Vector3f p = new Matrix4f(local).invert().transformPosition(new Vector3f((float) (cam.x - feet.x) + origin.x,
                (float) (cam.y - feet.y) + origin.y, (float) (cam.z - feet.z) + origin.z));
        return new double[] { p.x, p.y, p.z };
    }

    /**
     * The white streaks of the clips (animatic_clone_b.py, Flash): the tip of the whip while it flies fast (its last
     * 1/30 s) and the burst of its crack at the target; the head of the hammer coming down (three arcs: the middle and
     * the edge of its striking face, its other end, over its last 0.02 s; the clip draws them up to the blow, here a
     * moment more, shortening, so that a frame shows them whatever its time) and the burst of its blow on the ground.
     */
    private void flashes(EntityLiquidClone e, double t, float pt, Matrix4f local, VertexConsumerProvider vcp,
                         double[] eye) {
        if (e.attackKind == CloneMoves.HAMMER) {
            if (t >= CloneMoves.HIT - 0.05 && t <= CloneMoves.HIT + 0.02) {
                int n = 0;
                for (int j = 0; j < 9; ++j, ++n) {
                    CloneMoves.hammer(t - j * 0.0025, past);
                    if (past.head <= 0) {
                        break;
                    }
                    double k = past.head;
                    double[] d = past.headDir, u = CloneMoves.unit(new double[] { 0, -d[2], d[1] }); // X x d
                    double[] c = new double[3];
                    for (int i = 0; i < 3; ++i) {
                        c[i] = past.headAt[i] + d[i] * (CloneMoves.ZC_HEAD - CloneMoves.HAFT_END) * k;
                    }
                    for (int s = 0; s < 3; ++s) {
                        double sx = s < 2 ? 1 : -1, b = s == 1 ? 0.9 : 0;
                        double[] q = new double[3];
                        for (int i = 0; i < 3; ++i) {
                            q[i] = c[i] + u[i] * sx * CloneMoves.A_FACE * k + d[i] * b * CloneMoves.H_HEAD * k;
                        }
                        paths[s][j] = local(q);
                    }
                }
                if (n > 1) {
                    VertexConsumer vc = Flash.buffer(vcp);
                    for (double[][] path : paths) {
                        Flash.streak(vc, local, path, n, 0.011, 0.0015, eye);
                    }
                }
            }
            if (Flash.bursting(t, CloneMoves.HIT)) {
                double[] at = CloneMoves.IMPACT;
                Flash.burst(Flash.buffer(vcp), local, local(new double[] { at[0], at[1], at[2] + 0.15 }), t,
                        CloneMoves.HIT, 12, 0.18, 0.42, 0.020, eye);
            }
            return;
        }
        if (e.attackKind == CloneMoves.JAVELIN || e.sling == null) {
            return; // the javelin's: its own (ThrownRender, EntityLiquidJavelin)
        }
        if (t >= 0.80 && t <= 1.0) {
            double[] now = e.sling.end(t).clone(), before = e.sling.end(t - 1 / 48.0);
            double dx = now[0] - before[0], dy = now[1] - before[1], dz = now[2] - before[2];
            if (Math.sqrt(dx * dx + dy * dy + dz * dz) * 48 > 12) {
                for (int k = 0; k < 8; ++k) {
                    paths[0][k] = local(e.sling.end(t - k / 240.0));
                }
                Flash.streak(Flash.buffer(vcp), local, paths[0], 8, 0.012, 0.0015, eye);
            }
        }
        if (Flash.bursting(t, CloneMoves.T1)) {
            Flash.burst(Flash.buffer(vcp), local, local(targetPoint(e, pt)), t, CloneMoves.T1, 8, 0.12, 0.30, 0.015, eye);
        }
    }

    /** The javelin forming: thin and short, then its full size. */
    private static final class Stretch implements LiquidModel.Deform {

        double across = 1, along = 1;

        @Override
        public void apply(float x, float y, float z, float[] out) {
            out[0] = (float) (x * across);
            out[1] = (float) (y * across);
            out[2] = (float) (z * along);
        }

    }

    /** The model drawn, its right arm (and sleeve) through the cut if any. */
    private static void draw(PlayerEntityModel<EntityLiquidClone> model, MatrixStack ms, VertexConsumer vc, ElbowCut cut,
                             int light, int color) {
        if (cut == null) {
            model.render(ms, vc, light, OverlayTexture.DEFAULT_UV, color);
            return;
        }
        model.rightArm.visible = false;
        model.rightSleeve.visible = false;
        model.render(ms, vc, light, OverlayTexture.DEFAULT_UV, color);
        model.rightArm.visible = true;
        model.rightSleeve.visible = true;
        model.rightArm.render(ms, cut, light, OverlayTexture.DEFAULT_UV, color);
        model.rightSleeve.render(ms, cut, light, OverlayTexture.DEFAULT_UV, color);
    }

    /** The cut of the right arm at the elbow (ELBOW pixels below its pivot, on its axis), in the space of the vertices. */
    private static ElbowCut elbowCut(MatrixStack ms, PlayerEntityModel<?> model, boolean slimArms, VertexConsumer out) {
        ms.push();
        model.rightArm.rotate(ms);
        Vector3f e = ms.peek().getPositionMatrix().transformPosition(new Vector3f(
                (float) ((CloneMoves.AXIS_PX - CloneMoves.PIVOTS[CloneMoves.ARM_R][0]) + (slimArms ? 0.5 : 0)) / 16f,
                (float) CloneMoves.ELBOW_PX / 16f, 0));
        Vector3f n = ms.peek().getNormalMatrix().transform(new Vector3f(0, 1, 0)).normalize();
        ms.pop();
        return new ElbowCut(out, e, n);
    }

    /**
     * Cuts the quads of a box at a plane: what is past it (along n) is drawn on it, the faces across it shortened, the
     * skin cut with them (their texture coordinates moved alike), the end face brought up to it.
     */
    private static final class ElbowCut implements VertexConsumer {

        private final VertexConsumer out;
        private final float ex, ey, ez, nx, ny, nz;
        private final float[][] q = new float[4][11];
        private final int[] qc = new int[4], qo = new int[4], ql = new int[4];
        private int k;

        ElbowCut(VertexConsumer out, Vector3f e, Vector3f n) {
            this.out = out;
            ex = e.x;
            ey = e.y;
            ez = e.z;
            nx = n.x;
            ny = n.y;
            nz = n.z;
        }

        @Override
        public void vertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float vnx,
                           float vny, float vnz) {
            float[] a = q[k];
            a[0] = x;
            a[1] = y;
            a[2] = z;
            a[3] = u;
            a[4] = v;
            a[5] = vnx;
            a[6] = vny;
            a[7] = vnz;
            a[8] = (x - ex) * nx + (y - ey) * ny + (z - ez) * nz; // past the cut if > 0
            qc[k] = color;
            qo[k] = overlay;
            ql[k] = light;
            if (++k < 4) {
                return;
            }
            k = 0;
            for (int i = 0; i < 4; ++i) {
                float[] p = q[i];
                float px = p[0], py = p[1], pz = p[2], pu = p[3], pv = p[4];
                if (p[8] > 0) {
                    float[] o = q[(i + 3) % 4][8] <= 0 ? q[(i + 3) % 4] : q[(i + 1) % 4][8] <= 0 ? q[(i + 1) % 4] : null;
                    if (o != null) { // along the side, to the cut
                        float f = p[8] / (p[8] - o[8]);
                        px += (o[0] - px) * f;
                        py += (o[1] - py) * f;
                        pz += (o[2] - pz) * f;
                        pu += (o[3] - pu) * f;
                        pv += (o[4] - pv) * f;
                    } else { // the end face: onto the cut
                        px -= nx * p[8];
                        py -= ny * p[8];
                        pz -= nz * p[8];
                    }
                }
                out.vertex(px, py, pz, qc[i], pu, pv, qo[i], ql[i], p[5], p[6], p[7]);
            }
        }

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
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

    /**
     * The vertices of the model (in the world's axes around the eye) slumped into a mound while it rises from its
     * puddle or melts into it: the top first; each point ends at a distance from the middle growing as its height was
     * low, the high ones on top; then passed on.
     */
    private static final class Morph implements VertexConsumer {

        VertexConsumer out;
        private final float ox, oy, oz;
        private final double form, melt;

        Morph(Vector3f origin, double form, double melt) {
            this.ox = origin.x;
            this.oy = origin.y;
            this.oz = origin.z;
            this.form = form;
            this.melt = melt;
        }

        @Override
        public void vertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx,
                           float ny, float nz) {
            if (form < 1 || melt > 0) {
                double[] q = { x - ox, y - oy, z - oz };
                if (form < 1) {
                    slump(q, 1 - form);
                }
                if (melt > 0) {
                    slump(q, melt);
                }
                x = (float) (q[0] + ox);
                y = (float) (q[1] + oy);
                z = (float) (q[2] + oz);
            }
            out.vertex(x, y, z, color, u, v, overlay, light, nx, ny, nz);
        }

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            out.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            out.color(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            out.texture(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            out.overlay(u, v);
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            out.light(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            out.normal(x, y, z);
            return this;
        }

    }

    /** The slump of a point (relative to the feet, the world's axes) into the mound, m 0..1. */
    static void slump(double[] q, double m) {
        double x = q[0], y = q[1], z = q[2];
        double hn = Math.max(0, Math.min(1, y / SLUMP_H));
        double t = Math.max(0, Math.min(1, m * 1.35 - 0.35 * (1 - hn)));
        t = t * t * (3 - 2 * t);
        double r = Math.sqrt(x * x + z * z), k = 1 / Math.max(r, 0.05);
        double rf = MOUND_R * Math.pow(1 - hn, 0.6) + 0.03;
        double xf = x * k * rf, zf = z * k * rf, yf = MOUND_H * Math.sqrt(hn) * (1 - 0.5 * m) + 0.005;
        q[0] = x + (xf - x) * t;
        q[1] = y + (yf - y) * t;
        q[2] = z + (zf - z) * t;
    }

}
