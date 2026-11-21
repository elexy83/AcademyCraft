package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere;
import cn.academy.ability.vanilla.hydrohand.entity.EntitySerpents;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Draws the water serpents of a player (client only): the available ones orbit around him at heights spread from the
 * pelvis to above the head; the busy ones are drawn by what they do (armor shell, vortex, forming sphere, drill bit;
 * the strikes and the travels are EntityHydroFx).
 */
public class SerpentsRender extends LegacyEntityRender<EntitySerpents> {

    public SerpentsRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntitySerpents e, double x, double y, double z, float yaw, float partialTicks) {
        PlayerEntity player = e.player;
        if (player == null) {
            return;
        }
        HydroData data = HydroData.get(player);
        if (!data.active) {
            return;
        }
        double time = GameTimer.getTime();
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean firstPerson = player == mc.player && mc.options.getPerspective().isFirstPerson();

        WaterDraw.begin();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        // Exactly at the player (the effect entity follows him one tick late)
        Vec3d pos = e.getLerpedPos(partialTicks), pp = player.getLerpedPos(partialTicks);
        GL11.glTranslated(pp.x - pos.x, pp.y - pos.y, pp.z - pos.z);
        Vector3f cam = WaterDraw.camera();

        // The orbit slots are those of all the serpents, the busy ones are not drawn: the others don't move
        float alpha = firstPerson ? 0.5f : 0.78f;
        int idle = data.available();
        for (int i = 0; i < idle; ++i) {
            orbit(i, data.total, time, cam, alpha);
        }
        if (data.vortex) {
            vortex(time, cam, firstPerson ? 0.55f : 0.8f);
        }
        if (data.armor && !firstPerson) {
            WaterDraw.blob(new Vec3d(0, 0.95, 0), 0.62, 1.08, 0.62, cam, 0.3f, time * 0.4, 0.03, time);
        }
        if (data.sphere > 0) {
            if (e.sphereSince == 0) {
                e.sphereSince = time;
            }
            sphere(player, data.sphere, (float) Math.min(1, (time - e.sphereSince) / 0.6), partialTicks, time, cam,
                    firstPerson);
        } else {
            e.sphereSince = 0;
        }
        if (data.drill) {
            drill(player, partialTicks, time, cam);
        }
        GL11.glPopMatrix();
        WaterDraw.end();
    }

    /** Radius of a serpent at its head (it tapers to a point at its tail). */
    static final double SERPENT_RADIUS = 0.13;

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    /** Serpent i of n in its orbit (relative to the feet of the player). */
    private static void orbit(int i, int n, double time, Vector3f cam, float alpha) {
        double h = 0.85 + 1.4 * (n == 1 ? 0.5 : i / (double) (n - 1)); // pelvis -> above the head
        double radius = 1.05 + 0.22 * frac(i * 0.618 + 0.3);
        double dir = i % 2 == 0 ? 1 : -1;
        double speed = (0.75 + 0.35 * frac(i * 0.37 + 0.1)) * dir;
        double head = i * 2.399 + speed * time;
        int k = 14;
        double length = 1.6;
        Vec3d[] pts = new Vec3d[k + 1];
        double[] radii = new double[k + 1];
        for (int j = 0; j <= k; ++j) {
            double s = j / (double) k;
            double a = head - dir * length * s / radius;
            // The waves run from the head to the tail
            double r = radius + 0.07 * Math.sin(time * 1.7 - j * 0.5 + i);
            double yy = h + 0.13 * Math.sin(time * 2.3 - j * 0.45 + i * 1.3) + 0.05 * Math.sin(time * 0.9 + i);
            pts[j] = new Vec3d(Math.cos(a) * r, yy, Math.sin(a) * r);
            radii[j] = SERPENT_RADIUS * Math.pow(1 - s, 0.75); // the tail ends in a point
        }
        WaterDraw.tube(pts, radii, cam, alpha, -time * 1.5 - i * 0.37);
    }

    /** The 3 serpents of Serpent Vortex, spinning fast around the player, and the water they throw. */
    private static void vortex(double time, Vector3f cam, float alpha) {
        double radius = 2.3, speed = 9;
        for (int i = 0; i < 3; ++i) {
            double head = time * speed + i * Math.PI * 2 / 3;
            int k = 18;
            Vec3d[] pts = new Vec3d[k + 1];
            double[] radii = new double[k + 1];
            for (int j = 0; j <= k; ++j) {
                double s = j / (double) k;
                double a = head - 3.0 * s / radius;
                double yy = 1.0 + 0.12 * Math.sin(head * 0.7 - j * 0.4 + i);
                pts[j] = new Vec3d(Math.cos(a) * radius, yy, Math.sin(a) * radius);
                radii[j] = (SERPENT_RADIUS + 0.01) * Math.pow(1 - s, 0.7);
            }
            WaterDraw.tube(pts, radii, cam, alpha, -time * 4);
        }
        WaterDraw.ring(new Vec3d(0, 1.0, 0), radius + 0.4, alpha * 0.35f, time * 500);
        for (int i = 0; i < 10; ++i) {
            double a = time * speed + i * 0.63, f = frac(time * 2 + i * 0.37);
            Vec3d p = new Vec3d(Math.cos(a) * (radius + f * 1.2), 1.0 + 0.4 * f - 0.6 * f * f, Math.sin(a) * (radius + f * 1.2));
            WaterDraw.droplet(cam, p, 0.12, alpha * (float) (1 - f));
        }
    }

    /** The sphere of Hydro Sphere being formed in front of the player. */
    private static void sphere(PlayerEntity player, int serpents, float grow, float partialTicks, double time,
                               Vector3f cam, boolean firstPerson) {
        Vec3d look = player.getRotationVec(partialTicks);
        Vec3d c = new Vec3d(0, player.getStandingEyeHeight(), 0).add(look.multiply(firstPerson ? 1.6 : 1.4))
                .add(0, firstPerson ? -0.45 : -0.25, 0);
        double r = EntityHydroSphere.sizeFor(serpents) * (0.2 + 0.8 * grow);
        WaterDraw.blob(c, r, r, r, cam, firstPerson ? 0.55f : 0.8f, time * 0.8, 0.09, time);
        // Water still flowing in while it forms
        if (grow < 1) {
            for (int i = 0; i < serpents; ++i) {
                double a = i * Math.PI * 2 / serpents + time * 3;
                Vec3d from = new Vec3d(Math.cos(a) * 1.2, 0.9 + 1.4 * i / Math.max(1, serpents - 1.0), Math.sin(a) * 1.2);
                Vec3d head = from.lerp(c, grow);
                WaterDraw.streak(cam, from.lerp(c, Math.max(0, grow - 0.35)), head, 0.16, 0.6f * (1 - grow));
            }
        }
    }

    /**
     * Hydro Drill: the serpent becomes a drill bit of water, alone at the aimed block (no jet from the player): a
     * cone pointing into the block, with spiral ridges turning around it, and spray at its tip.
     */
    private static void drill(PlayerEntity player, float partialTicks, double time, Vector3f cam) {
        Vec3d feet = player.getLerpedPos(partialTicks);
        Vec3d eye = player.getCameraPosVec(partialTicks).subtract(feet);
        HitResult hit = player.raycast(9, partialTicks, false);
        Vec3d end = hit.getPos().subtract(feet);
        Vec3d axis = end.subtract(eye);
        double len = axis.length();
        if (len < 1.2) {
            return;
        }
        Vec3d dir = axis.multiply(1 / len);
        Vec3d side = dir.crossProduct(new Vec3d(0, 1, 0));
        side = side.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : side.normalize();
        Vec3d up = side.crossProduct(dir);
        double bitLength = 0.95, baseRadius = 0.3;
        Vec3d tip = hit.getType() == HitResult.Type.BLOCK ? end.add(dir.multiply(0.04)) : end;
        // The cone, its tip first (rounded), closed at its base
        int k = 10;
        Vec3d[] pts = new Vec3d[k + 2];
        double[] radii = new double[k + 2];
        for (int j = 0; j <= k; ++j) {
            double s = j / (double) k;
            pts[j] = tip.subtract(dir.multiply(bitLength * s));
            radii[j] = 0.02 + baseRadius * s;
        }
        pts[k + 1] = tip.subtract(dir.multiply(bitLength + 0.14));
        radii[k + 1] = 0;
        WaterDraw.tube(pts, radii, cam, 0.7f, -time * 3);
        // Spiral ridges turning around it: the spin
        for (int h = 0; h < 3; ++h) {
            int m = 18;
            Vec3d[] ridge = new Vec3d[m + 1];
            double[] ridgeR = new double[m + 1];
            for (int q = 0; q <= m; ++q) {
                double s = q / (double) m;
                double a = time * 22 + h * Math.PI * 2 / 3 + s * Math.PI * 3;
                double r = (0.02 + baseRadius * s) * 1.04;
                ridge[q] = tip.subtract(dir.multiply(bitLength * s))
                        .add(side.multiply(Math.cos(a) * r)).add(up.multiply(Math.sin(a) * r));
                ridgeR[q] = 0.012 + 0.035 * s;
            }
            WaterDraw.tube(ridge, ridgeR, cam, 0.9f, -time * 5);
        }
        for (int i = 0; i < 8; ++i) {
            double f = frac(time * 3 + i * 0.29);
            double a = i * 0.785 + time * 6;
            Vec3d spray = tip.subtract(dir.multiply(0.1 + 0.35 * f))
                    .add(side.multiply(Math.cos(a) * 0.5 * f)).add(up.multiply(Math.sin(a) * 0.5 * f));
            WaterDraw.droplet(cam, spray, 0.1, 0.75f * (float) (1 - f));
        }
    }

}
