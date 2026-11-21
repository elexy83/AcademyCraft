package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.ability.vanilla.mentalout.entity.EntityMindField;
import cn.academy.ability.vanilla.mentalout.entity.EntityMindRing;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * The visual effects of Mental Out (client only), triggered by MOEffects.
 */
public final class MOEffectsClient {

    private MOEffectsClient() {}

    private static final Random RNG = Random.create();

    private static double rnd(double a, double b) {
        return a + RNG.nextDouble() * (b - a);
    }

    private static int rndi(int a, int b) {
        return a + RNG.nextInt(b - a + 1);
    }

    /** Brighter version of a color, for the cores of the effects. */
    private static int light(int argb) {
        int r = Math.min(255, ((argb >> 16) & 255) + 60), g = Math.min(255, ((argb >> 8) & 255) + 60);
        int b = Math.min(255, (argb & 255) + 60);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static EntityMindRing ring(Entity at, int style, int color, float from, float to, int life, int delay,
                                       double heightFraction, double extra) {
        World world = at.getWorld();
        EntityMindRing ring = new EntityMindRing(world);
        ring.style = style;
        ring.color = color;
        ring.startSize = from;
        ring.endSize = to;
        ring.life = life;
        ring.delay = delay;
        ring.following(at, heightFraction, extra);
        world.spawnEntity(ring);
        return ring;
    }

    /** A burst of stars and glows from a point. */
    private static void burst(World world, double x, double y, double z, int color, int stars, int glows, double speed) {
        for (int i = 0; i < stars + glows; ++i) {
            double theta = rnd(0, Math.PI * 2), phi = Math.acos(rnd(-1, 1));
            double s = rnd(0.4, 1.0) * speed;
            double vx = Math.sin(phi) * Math.cos(theta) * s, vy = Math.cos(phi) * s + 0.01, vz = Math.sin(phi) * Math.sin(theta) * s;
            if (i < stars) {
                MOParticles.star(world, x, y, z, vx, vy, vz, light(color), (float) rnd(0.14, 0.24), rndi(10, 18));
            } else {
                MOParticles.glow(world, x, y, z, vx, vy, vz, color, (float) rnd(0.06, 0.11), rndi(12, 22));
            }
        }
    }

    /** The signal of the remote reaches a mind: rings facing the viewer and a burst at the head. */
    public static void hit(Entity target, int color) {
        float w = target.getWidth();
        ring(target, EntityMindRing.STYLE_CAMERA, color, 0.3f, 1.8f + w, 14, 0, 0.85, 0);
        ring(target, EntityMindRing.STYLE_CAMERA, color, 0.3f, 1.2f + w, 12, 4, 0.85, 0);
        burst(target.getWorld(), target.getX(), target.getY() + target.getHeight() * 0.85, target.getZ(), color, 8, 8, 0.07);
    }

    /** A small puff (a mind that resisted, a released mind). */
    public static void puff(Entity target, int color) {
        burst(target.getWorld(), target.getX(), target.getY() + target.getHeight() * 0.8, target.getZ(), color, 2, 7, 0.035);
    }

    /** The halo of a frozen mind, for the whole freeze. */
    public static void halo(Entity target, int ticks, int color) {
        ring(target, EntityMindRing.STYLE_HALO, color, 0, target.getWidth() * 0.9f + 0.55f, ticks, 0, 1.0, 0.3);
    }

    /** The discreet mark of a controlled mob. */
    public static void mark(Entity target, int color) {
        World world = target.getWorld();
        double y = target.getY() + target.getHeight() + 0.25;
        for (int i = 0; i < 2; ++i) {
            MOParticles.star(world, target.getX() + rnd(-0.2, 0.2), y + rnd(0, 0.15), target.getZ() + rnd(-0.2, 0.2),
                    0, rnd(0.012, 0.025), 0, light(color), (float) rnd(0.1, 0.16), rndi(14, 22));
        }
    }

    /** Power rising around the body (Berserk Mode). */
    public static void aura(Entity target, int color) {
        ring(target, EntityMindRing.STYLE_GROUND, color, 0.6f, 3.4f, 16, 0, 0, 0.05);
        ring(target, EntityMindRing.STYLE_GROUND, color, 0.4f, 2.4f, 14, 5, 0, 0.05);
        World world = target.getWorld();
        for (int i = 0; i < 26; ++i) {
            double a = rnd(0, Math.PI * 2), r = rnd(0.3, 0.7);
            MOParticles.glow(world, target.getX() + Math.cos(a) * r, target.getY() + rnd(0, 0.4), target.getZ() + Math.sin(a) * r,
                    0, rnd(0.06, 0.13), 0, color, (float) rnd(0.07, 0.12), rndi(12, 20));
        }
        burst(world, target.getX(), target.getY() + target.getHeight() * 0.6, target.getZ(), color, 10, 0, 0.09);
    }

    /** The zone of a skill: an expanding field sphere around the caster. */
    public static void field(Entity center, float radius, int color) {
        World world = center.getWorld();
        EntityMindField field = new EntityMindField(world);
        field.setPosition(center.getX(), center.getY() + center.getHeight() * 0.5, center.getZ());
        field.radius = radius;
        field.color = color;
        // A bigger zone takes longer to expand (Exterior reaches 200 blocks)
        field.growTicks = (int) Math.max(12, Math.min(40, 10 + radius * 0.12f));
        field.life = field.growTicks + 16;
        world.spawnEntity(field);
        burst(world, center.getX(), center.getY() + center.getHeight() * 0.6, center.getZ(), color, 14, 6, 0.12);
    }

    /** Incantation: glows spiralling up around the caster, every tick (all the clients that see the caster). */
    public static void incant(Entity caster, int tick, float progress, int color) {
        World world = caster.getWorld();
        double radius = 0.95 - 0.35 * progress;
        for (int i = 0; i < 2; ++i) {
            double a = tick * 0.38 + Math.PI * i;
            double y = caster.getY() + 0.1 + (tick % 24) / 24.0 * caster.getHeight();
            MOParticles.glow(world, caster.getX() + Math.cos(a) * radius, y, caster.getZ() + Math.sin(a) * radius,
                    -Math.sin(a) * 0.02, 0.015, Math.cos(a) * 0.02, color, (float) rnd(0.06, 0.1), rndi(8, 12));
        }
        if (tick % 6 == 0) {
            double a = rnd(0, Math.PI * 2);
            MOParticles.star(world, caster.getX() + Math.cos(a) * radius, caster.getY() + rnd(0.3, caster.getHeight()),
                    caster.getZ() + Math.sin(a) * radius, 0, 0.02, 0, light(color), (float) rnd(0.1, 0.16), rndi(10, 14));
        }
    }

    /** The incantation is complete. */
    public static void ready(Entity caster, int color) {
        burst(caster.getWorld(), caster.getX(), caster.getY() + caster.getHeight() * 0.6, caster.getZ(), color, 10, 4, 0.06);
    }

}
