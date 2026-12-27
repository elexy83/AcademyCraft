package cn.academy.enemy.sogiita.client;

import cn.academy.enemy.sogiita.GunhaParticles;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;

/**
 * Sogiita Gunha's colored particles (GunhaParticles): vanilla sprites tinted by the effect's color, fully bright. An
 * explosion (its frames, fast), a puff of smoke (the campfire smoke, long, rising, fading), a spark (the firework
 * sparks, fading).
 */
public class GunhaParticle extends SpriteBillboardParticle {

    public static final int BURST = 0, SMOKE = 1, SPARK = 2;

    private final SpriteProvider sprites;
    private final int kind;
    private final float baseAlpha;

    GunhaParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
                  GunhaParticles.Effect fx, SpriteProvider sprites, int kind) {
        super(world, x, y, z);
        this.sprites = sprites;
        this.kind = kind;
        velocityX = vx;
        velocityY = vy;
        velocityZ = vz;
        int c = fx.color();
        float k = 0.88f + random.nextFloat() * 0.12f;
        red = ((c >> 16) & 255) / 255f * k;
        green = ((c >> 8) & 255) / 255f * k;
        blue = (c & 255) / 255f * k;
        scale = fx.size() * (0.85f + random.nextFloat() * 0.3f);
        collidesWithWorld = false;
        switch (kind) {
            case BURST -> {
                maxAge = 7 + random.nextInt(5);
                velocityMultiplier = 0.7f;
                gravityStrength = 0;
                baseAlpha = 1;
            }
            case SMOKE -> {
                maxAge = 50 + random.nextInt(40);
                velocityMultiplier = 0.92f;
                gravityStrength = -0.004f;
                baseAlpha = 0.85f;
            }
            default -> {
                maxAge = 10 + random.nextInt(8);
                velocityMultiplier = 0.86f;
                gravityStrength = 0;
                baseAlpha = 1;
            }
        }
        alpha = baseAlpha;
        setSpriteForAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (dead) {
            return;
        }
        setSpriteForAge(sprites);
        float f = (float) age / maxAge;
        if (kind == SMOKE) {
            alpha = baseAlpha * (f < 0.65f ? 1 : (1 - f) / 0.35f);
            scale *= 1.006f;
        } else if (kind == SPARK) {
            alpha = 1 - f;
        }
    }

    @Override
    public ParticleTextureSheet getType() {
        return kind == BURST ? ParticleTextureSheet.PARTICLE_SHEET_OPAQUE : ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getBrightness(float tint) {
        return 0xF000F0;
    }

    /** The factory of one of the three kinds. */
    public record Factory(SpriteProvider sprites, int kind) implements ParticleFactory<GunhaParticles.Effect> {

        @Override
        public Particle createParticle(GunhaParticles.Effect fx, ClientWorld world, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new GunhaParticle(world, x, y, z, vx, vy, vz, fx, sprites, kind);
        }

    }

}
