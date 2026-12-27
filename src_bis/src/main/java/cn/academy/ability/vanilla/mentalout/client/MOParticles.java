package cn.academy.ability.vanilla.mentalout.client;

import cn.academy.Resources;
import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.particle.ParticleFactory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The particles of Mental Out (client only), LambdaLib2 particles like the Teleporter / Meltdowner ones: a soft glow
 * and a four-point star, white textures tinted with the effect color.
 */
public final class MOParticles {

    private MOParticles() {}

    private static ParticleFactory glowFactory, starFactory, heartFactory;

    private static ParticleFactory factory(int kind) {
        if (glowFactory == null) {
            glowFactory = new ParticleFactory(template("effects/mo_particle"));
            starFactory = new ParticleFactory(template("effects/mo_star"));
            heartFactory = new ParticleFactory(template("effects/mo_heart"));
        }
        return kind == 1 ? starFactory : kind == 2 ? heartFactory : glowFactory;
    }

    private static Particle template(String texture) {
        Particle t = new Particle((World) null);
        t.texture = Resources.getTexture(texture);
        t.size = 0.15f;
        t.hasLight = false;
        t.color.set(255, 255, 255, 255);
        t.fadeInTime = 2;
        return t;
    }

    public static void glow(World world, double x, double y, double z, double vx, double vy, double vz,
                            int argb, float size, int life) {
        spawn(0, world, x, y, z, vx, vy, vz, argb, size, life);
    }

    public static void star(World world, double x, double y, double z, double vx, double vy, double vz,
                            int argb, float size, int life) {
        spawn(1, world, x, y, z, vx, vy, vz, argb, size, life);
    }

    /** A heart (Affection Implant). */
    public static void heart(World world, double x, double y, double z, double vx, double vy, double vz,
                             int argb, float size, int life) {
        spawn(2, world, x, y, z, vx, vy, vz, argb, size, life);
    }

    private static void spawn(int kind, World world, double x, double y, double z, double vx, double vy, double vz,
                              int argb, float size, int life) {
        Particle p = factory(kind).next(world, new Vec3d(x, y, z), new Vec3d(vx, vy, vz));
        p.color.set((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255);
        p.size = size;
        p.fadeAfter(life, Math.max(4, life / 2));
        world.spawnEntity(p);
    }

}
