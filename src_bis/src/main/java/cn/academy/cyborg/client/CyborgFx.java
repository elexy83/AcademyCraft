package cn.academy.cyborg.client;

import cn.academy.client.sound.ACSounds;
import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgData.Act;
import cn.academy.cyborg.CyborgEffects;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.EntityWaterSlash;
import cn.academy.cyborg.WaterSlash;
import cn.academy.entity.EntityRailgunFX;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.joml.Matrix4f;

/**
 * What the cyborg parts of the players around do, seen by this client (client only, see CYBORG.md): the ray of the railgun arm,
 * the wave of the blade of nitrogen, the ice, the pulse of the eye that hears and the outlines of what it found.
 */
public final class CyborgFx implements CyborgData.ClientHook {

    CyborgFx() {}

    /** The pulse: how fast it goes (blocks per tick), how long what it found stays visible (ticks). */
    private static final float WAVE = 1.5f;
    static final int ECHO_TIME = 80;
    /** One color for everyone: it must not tell who they are. */
    private static final int OUTLINE = 0x74EBFF;

    /** Where this client's player was when his eye sent its pulse. */
    private static Vec3d echoAt = Vec3d.ZERO;

    @Override
    public void onAct(PlayerEntity p, CyborgData d, Act act, int arg) {
        World w = p.getWorld();
        Random r = p.getRandom();
        switch (act) {
            case SHOT -> {
                if (arg > 0) {   // with its own capacitor (the skill draws its own ray)
                    w.spawnEntity(new EntityRailgunFX(p, arg / 10.0));
                    ACSounds.playClient(w, p.getX(), p.getY(), p.getZ(), "em.railgun", SoundCategory.PLAYERS, 0.5f, 1.15f);
                }
            }
            case WAVE -> {
                d.slash = WaterSlash.unpack(arg, p.getEyePos(), p.getScale());
                d.slashEnd = WaterSlash.end(arg);
                EntityWaterSlash wave = new EntityWaterSlash(w, p, d.slash, d.slashEnd);
                d.slashReach = wave.reach;
                w.spawnEntity(wave);
            }
            case ECHO -> {
                if (p == MinecraftClient.getInstance().player) {
                    echoAt = p.getPos();
                }
            }
            case FREEZE -> {
                for (int i = 0; i < 40; ++i) {
                    w.addParticle(ParticleTypes.SNOWFLAKE, p.getParticleX(0.9), p.getRandomBodyY(), p.getParticleZ(0.9),
                            (r.nextFloat() - 0.5) * 0.12, r.nextFloat() * 0.10, (r.nextFloat() - 0.5) * 0.12);
                }
            }
            case THAW -> {
                BlockStateParticleEffect ice = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ICE.getDefaultState());
                for (int i = 0; i < 70; ++i) {
                    w.addParticle(ice, p.getParticleX(0.8), p.getRandomBodyY(), p.getParticleZ(0.8), (r.nextFloat() - 0.5) * 6,
                            r.nextFloat() * 4, (r.nextFloat() - 0.5) * 6);
                }
            }
            default -> {}
        }
    }

    @Override
    public void tick(PlayerEntity p, CyborgData d) {
        if (!d.any()) {
            d.needles = d.prevNeedles = 0;
            return;
        }
        if (d.has(CyborgPart.MICROMANIPULATOR)) {
            MinecraftClient mc = MinecraftClient.getInstance();
            boolean mining = d.usable(CyborgPart.MICROMANIPULATOR) && (p == mc.player ?
                    mc.interactionManager != null && mc.interactionManager.isBreakingBlock() : p.handSwinging);
            d.prevNeedles = d.needles;
            d.needles = MathHelper.clamp(d.needles + (mining ? 0.34f : -0.12f), 0, 1);
        }
        if (p == MinecraftClient.getInstance().player && d.has(CyborgPart.ECHO_FILTER_EYE)) {
            float t = d.since(Act.ECHO, 0);
            if (t >= 0 && t * WAVE < CyborgEffects.ECHO_RANGE) {
                wave(p, (t + 1) * WAVE);
            }
        }
    }

    // ---- The eye that hears

    /** The pulse runs on the ground around him. */
    private static void wave(PlayerEntity p, float radius) {
        World w = p.getWorld();
        Random r = p.getRandom();
        int n = (int) (2 * Math.PI * radius / 1.1), top = MathHelper.floor(echoAt.y) + 3;
        BlockPos.Mutable at = new BlockPos.Mutable();
        for (int i = 0; i < n; ++i) {
            double a = 2 * Math.PI * (i + r.nextFloat()) / n, x = echoAt.x + Math.cos(a) * radius, z = echoAt.z + Math.sin(a) * radius;
            for (int y = top; y > top - 10; --y) {
                at.set(x, y, z);
                VoxelShape s = w.getBlockState(at).getCollisionShape(w, at);
                if (!s.isEmpty()) {
                    if (y < top) {   // (else: inside a wall)
                        w.addParticle(ParticleTypes.SCULK_CHARGE_POP, x, y + s.getMax(Direction.Axis.Y) + 0.06, z, 0, 0.02, 0);
                    }
                    break;
                }
            }
        }
    }

    /** Whether this client's player hears that one through the walls (MinecraftClientMixin draws his outline). */
    public static boolean hears(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || e == p || !(e instanceof LivingEntity) || e instanceof ArmorStandEntity || e.isSpectator()) {
            return false;
        }
        CyborgData d = CyborgData.find(p);
        if (d == null || !d.any() || !d.usable(CyborgPart.ECHO_FILTER_EYE)) {
            return false;
        }
        float t = d.since(Act.ECHO, 0);
        double reach = Math.min(t * WAVE, CyborgEffects.ECHO_RANGE);
        return t >= 0 && t < ECHO_TIME && e.squaredDistanceTo(echoAt) < reach * reach;
    }

    public static int outlineColor() {
        return OUTLINE;
    }

    // ---- The screen

    /** A ring on the screen, its edges fading. */
    static void ring(DrawContext ctx, float x, float y, float radius, float thick, float red, float green, float blue, float alpha) {
        VertexConsumer vc = ctx.getVertexConsumers().getBuffer(RenderLayer.getGui());
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        int n = 48;
        for (int side = 0; side < 2; ++side) {
            float r0 = side == 0 ? radius - thick : radius, r1 = side == 0 ? radius : radius + thick * 0.5f;
            float a0 = side == 0 ? 0 : alpha, a1 = side == 0 ? alpha : 0;
            for (int i = 0; i < n; ++i) {
                double p = 2 * Math.PI * i / n, q = 2 * Math.PI * (i + 1) / n;
                float c0 = (float) Math.cos(p), s0 = (float) Math.sin(p), c1 = (float) Math.cos(q), s1 = (float) Math.sin(q);
                vc.vertex(m, x + c0 * r0, y + s0 * r0, 0).color(red, green, blue, a0);
                vc.vertex(m, x + c1 * r0, y + s1 * r0, 0).color(red, green, blue, a0);
                vc.vertex(m, x + c1 * r1, y + s1 * r1, 0).color(red, green, blue, a1);
                vc.vertex(m, x + c0 * r1, y + s0 * r1, 0).color(red, green, blue, a1);
            }
        }
        ctx.draw();
    }

}
