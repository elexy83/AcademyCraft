package cn.academy.enemy.sogiita;

import cn.academy.AcademyCraft;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/**
 * Sogiita Gunha's colorful effects (not part of the original mod): his explosions of colored smoke, the smoke of his
 * rainbow wall, the sparks gathering in his fist. One effect (a color, a size) for three particle types drawn with
 * vanilla sprites tinted by the color (GunhaParticle on the client): the frames of the explosion, of the campfire
 * smoke, of the firework sparks. The server sends them to the players up to 192 blocks away, forced (their particle
 * setting and distance don't hide them): his fights are seen from afar.
 */
public final class GunhaParticles {

    private GunhaParticles() {}

    /** A colored particle: its color (0xRRGGBB) and size (the half width of the sprite, in blocks). */
    public record Effect(ParticleType<Effect> type, int color, float size) implements ParticleEffect {

        @Override
        public ParticleType<?> getType() {
            return type;
        }

        static MapCodec<Effect> codec(ParticleType<Effect> type) {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                    Codec.INT.fieldOf("color").forGetter(Effect::color),
                    Codec.FLOAT.fieldOf("size").forGetter(Effect::size)
            ).apply(i, (color, size) -> new Effect(type, color, size)));
        }

        static PacketCodec<RegistryByteBuf, Effect> packetCodec(ParticleType<Effect> type) {
            return PacketCodec.tuple(PacketCodecs.INTEGER, Effect::color, PacketCodecs.FLOAT, Effect::size,
                    (color, size) -> new Effect(type, color, size));
        }

    }

    public static final ParticleType<Effect> BURST = FabricParticleTypes.complex(true, Effect::codec, Effect::packetCodec);
    public static final ParticleType<Effect> SMOKE = FabricParticleTypes.complex(true, Effect::codec, Effect::packetCodec);
    public static final ParticleType<Effect> SPARK = FabricParticleTypes.complex(true, Effect::codec, Effect::packetCodec);

    /** His colors: red, orange, yellow, green, cyan, blue, violet, pink. */
    public static final int[] RAINBOW = { 0xFF2E2E, 0xFF8A1E, 0xFFE03A, 0x3BE04A, 0x2EE0E6, 0x3A6BFF, 0xA84BFF, 0xFF4FB4 };

    public static void register() {
        Registry.register(Registries.PARTICLE_TYPE, AcademyCraft.id("gunha_burst"), BURST);
        Registry.register(Registries.PARTICLE_TYPE, AcademyCraft.id("gunha_smoke"), SMOKE);
        Registry.register(Registries.PARTICLE_TYPE, AcademyCraft.id("gunha_spark"), SPARK);
    }

    public static int color(Random r) {
        return RAINBOW[r.nextInt(RAINBOW.length)];
    }

    public static Effect burst(int color, float size) {
        return new Effect(BURST, color, size);
    }

    public static Effect smoke(int color, float size) {
        return new Effect(SMOKE, color, size);
    }

    public static Effect spark(int color, float size) {
        return new Effect(SPARK, color, size);
    }

    /**
     * Sends particles to the players up to 192 blocks away (forced). count 0: one particle moving at (dx, dy, dz) x
     * speed; otherwise count particles spread by (dx, dy, dz), moving at random x speed.
     */
    public static void send(ServerWorld w, ParticleEffect p, double x, double y, double z, int count, double dx, double dy,
                            double dz, double speed) {
        for (ServerPlayerEntity pl : w.getPlayers()) {
            if (pl.squaredDistanceTo(x, y, z) < 192 * 192) {
                w.spawnParticles(pl, p, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }

    /** An explosion of colored smoke: n puffs of random colors around p (spread), each of about the given size. */
    public static void explosion(ServerWorld w, Vec3d p, float size, int n, double spread) {
        Random r = w.random;
        for (int i = 0; i < n; ++i) {
            float s = size * (0.75f + r.nextFloat() * 0.5f);
            send(w, burst(color(r), s), p.x + (r.nextDouble() - 0.5) * 2 * spread, p.y + (r.nextDouble() - 0.5) * 2 * spread,
                    p.z + (r.nextDouble() - 0.5) * 2 * spread, 1, 0, 0, 0, 0);
        }
    }

    /** An explosion of smoke of one color: n puffs around p (spread), each of about the given size. */
    public static void explosion(ServerWorld w, Vec3d p, float size, int n, double spread, int color) {
        Random r = w.random;
        for (int i = 0; i < n; ++i) {
            float s = size * (0.75f + r.nextFloat() * 0.5f);
            send(w, burst(color, s), p.x + (r.nextDouble() - 0.5) * 2 * spread, p.y + (r.nextDouble() - 0.5) * 2 * spread,
                    p.z + (r.nextDouble() - 0.5) * 2 * spread, 1, 0, 0, 0, 0);
        }
    }

    /**
     * A jet of smoke of one color shot from p along dir: n puffs flying out to between 0.3 and len blocks (they slow
     * down, then linger like the smoke of his rainbow wall), wider and bigger the farther they go.
     */
    public static void stream(ServerWorld w, Vec3d p, Vec3d dir, double len, int color, int n) {
        Random r = w.random;
        Vec3d d = dir.normalize();
        Vec3d u = (Math.abs(d.y) < 0.9 ? d.crossProduct(new Vec3d(0, 1, 0)) : d.crossProduct(new Vec3d(1, 0, 0))).normalize();
        Vec3d v = d.crossProduct(u);
        for (int i = 0; i < n; ++i) {
            double f = (i + r.nextDouble()) / n;
            double dist = 0.3 + f * (len - 0.3), spread = 0.15 + 0.5 * f;
            // a smoke puff slows by 0.92 a tick: it travels 12.5 times its first speed
            Vec3d vel = d.multiply(dist).add(u.multiply(r.nextGaussian() * spread)).add(v.multiply(r.nextGaussian() * spread))
                    .multiply(1 / 12.5);
            float size = (float) (0.45 + 0.85 * f) * (0.85f + r.nextFloat() * 0.3f);
            send(w, smoke(color, size), p.x, p.y, p.z, 0, vel.x, vel.y, vel.z, 1);
        }
    }

    /** Sparks flying out of p in every direction, of random colors. */
    public static void sparks(ServerWorld w, Vec3d p, int n, double speed) {
        sparks(w, p, n, speed, -1);
    }

    /** Sparks flying out of p in every direction, of one color (-1: random colors). */
    public static void sparks(ServerWorld w, Vec3d p, int n, double speed, int color) {
        Random r = w.random;
        for (int i = 0; i < n; ++i) {
            Vec3d v = new Vec3d(r.nextGaussian(), r.nextGaussian() * 0.6 + 0.2, r.nextGaussian()).normalize().multiply(speed);
            send(w, spark(color < 0 ? color(r) : color, 0.18f), p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
        }
    }

}
