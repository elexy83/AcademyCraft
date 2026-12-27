package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.HashSet;
import java.util.Set;

/**
 * Liquid Hammer (Liquid Shadow, level 2): hold to raise a great hammer of liquid metal (2 capsules, given back after),
 * release to smash the ground in front: the hammer hits what is under it, the wave hurts and lifts what stands around.
 * The longer the charge (0.8 to 3 s), the stronger. With Enchanted Alloy: Density (more damage), Breach (ignores a
 * part of the armor), Wind Burst (the player bounces up). Its movement is the approved animatic (HammerAnim): it sets
 * at the least charge, the slam takes SWING ticks, then it strikes.
 */
public class LiquidHammer extends Skill {

    public static final LiquidHammer INSTANCE = new LiquidHammer();

    /** Ticks of charge needed, and for the full charge. */
    private static final int MIN_CHARGE = 16, FULL_CHARGE = 60;
    /** Ticks from the release to the impact (the slam, HammerAnim.SLAM). */
    private static final int SWING = 5;
    /** How far in front the head strikes (on flat ground, HammerAnim). */
    public static final double REACH = 2.0;

    private LiquidHammer() {
        super("liquid_hammer", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    /** Where the player looks, level. */
    static Vec3d forward(PlayerEntity player) {
        Vec3d look = player.getRotationVec(1);
        Vec3d fwd = new Vec3d(look.x, 0, look.z);
        return fwd.lengthSquared() < 1e-6 ? new Vec3d(0, 0, 1) : fwd.normalize();
    }

    /** Where the hammer's head strikes: the ground REACH in front of the player (both sides). */
    public static Vec3d ground(PlayerEntity player) {
        Vec3d front = player.getPos().add(forward(player).multiply(REACH));
        HitResult ground = player.getWorld().raycast(new RaycastContext(front.add(0, 1.5, 0), front.add(0, -3, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        return ground.getType() == HitResult.Type.MISS ? front : ground.getPos();
    }

    public static class Ctx extends LSContext.Charge<LiquidHammer> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean start() {
            if (!LSHelper.has(player, 2)) {
                return false;
            }
            data().setHammer(true);
            LSHelper.play(player, LSSounds.CHARGE, 1.0f, 1.0f);
            return true;
        }

        private float mult, breach, alloy;

        @Override
        protected void release() {
            if (ticks < MIN_CHARGE || !LSHelper.has(player, 2) || !consume(lerp(35, 25), lerp(150, 100))) {
                return;
            }
            float charge = MathUtils.clampf(0, 1, (ticks - MIN_CHARGE) / (float) (FULL_CHARGE - MIN_CHARGE));
            alloy = LSHelper.alloy(player);
            float density = alloy < 0 ? 0 : MathUtils.lerpf(0.3f, 0.6f, alloy);
            breach = alloy < 0 ? 0 : MathUtils.lerpf(0.3f, 0.6f, alloy);
            mult = (1 + 0.5f * charge) * (1 + density);
            // swung down: it strikes when its head reaches the ground
            data().setHammer(false);
            LSEffects.swing(player);
            linger = SWING;
            ctx.setCooldown((int) lerp(80, 40));
            ctx.addSkillExp(0.006f);
            alloyExp();
        }

        @Override
        protected void landed() {
            Vec3d fwd = forward(player);
            Vec3d impact = ground(player);
            Set<LivingEntity> hit = new HashSet<>();
            float impactDamage = lerp(10, 22) * mult;
            for (LivingEntity e : player.getWorld().getEntitiesByClass(LivingEntity.class, new Box(impact, impact).expand(1.8, 2, 1.8),
                    e -> LSHelper.isFoe(player, e))) {
                LSHelper.attack(ctx, e, impactDamage, breach);
                LSHelper.push(e, fwd, 0.4, 0.5);
                hit.add(e);
            }
            float radius = lerp(4, 7), waveDamage = lerp(5, 12) * mult;
            for (LivingEntity e : player.getWorld().getEntitiesByClass(LivingEntity.class,
                    new Box(impact, impact).expand(radius, 1.5, radius), e -> LSHelper.isFoe(player, e))) {
                double d = Math.sqrt(e.squaredDistanceTo(impact.x, e.getY(), impact.z));
                if (hit.contains(e) || d > radius || !e.isOnGround()) {
                    continue;
                }
                Vec3d out = new Vec3d(e.getX() - impact.x, 0, e.getZ() - impact.z);
                out = out.lengthSquared() < 1e-6 ? fwd : out.normalize();
                LSHelper.attack(ctx, e, waveDamage * (float) (1 - 0.5 * d / radius), breach);
                LSHelper.push(e, out, 0.4, 0.55);
            }
            LSEffects.slam(player, impact, radius);
            LSHelper.play(player, impact, LSSounds.SLAM, 1.2f, 1.0f);
            if (alloy >= 0) { // Wind Burst
                player.addVelocity(0, 0.9, 0);
                player.velocityModified = true;
                player.fallDistance = 0;
            }
        }

        @Override
        protected void end() {
            data().setHammer(false);
        }

    }

}
