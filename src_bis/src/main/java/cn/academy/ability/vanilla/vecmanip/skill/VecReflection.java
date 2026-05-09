package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.ability.context.ContextManager;
import cn.academy.ability.context.KeyDelegate;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Vec Reflection — VecManip level 4.
 * Toggle: while active, reflects nearby projectiles toward the player's look target.
 * Fireballs are killed and respawned aimed at the look target.
 *
 * Port of VecReflection.scala (Forge 1.12.2).
 * Simplified: damage reflection event hook and ReflectEvent not ported.
 *
 * Parameters:
 *   tickConsumption   = lerp(15, 11, exp) per tick
 *   entityConsumption = lerp(300, 160, exp) per reflected projectile
 *   range             = 4 blocks
 */
public class VecReflection extends Skill {

    public static final VecReflection INSTANCE = new VecReflection();

    private VecReflection() { super("vec_reflection", 4); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        Skill self = this;
        Context<?>[] current = {null};
        rt.addKey(keyID, new KeyDelegate() {
            @Override
            public void onKeyDown() {
                if (current[0] != null && current[0].getStatus() == Context.Status.ALIVE) {
                    current[0].terminate();
                    current[0] = null;
                } else {
                    current[0] = new VRContext(getPlayer(), (VecReflection) self);
                    ContextManager.instance.activate(current[0]);
                }
            }
            @Override public void onKeyTick()  {}
            @Override public void onKeyUp()    {}
            @Override public void onKeyAbort() {
                if (current[0] != null) { current[0].terminate(); current[0] = null; }
            }
            @Override public KeyDelegate.DelegateState getState() {
                return (current[0] != null && current[0].getStatus() == Context.Status.ALIVE)
                        ? KeyDelegate.DelegateState.ACTIVE : KeyDelegate.DelegateState.IDLE;
            }
            @Override public Identifier getIcon() { return self.getHintIcon(); }
        });
    }

    public static class VRContext extends Context<VecReflection> {

        private final Set<Entity> visited = new HashSet<>();

        public VRContext(PlayerEntity p, VecReflection s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_TICK, args -> { if (!isRemote()) s_tick(); });
        }

        private void s_tick() {
            float exp             = AbilityData.get(player).getSkillExp(skill);
            float tickConsumption = lerp(15, 11, exp);
            float entConsumption  = lerp(300, 160, exp);

            if (!CPData.get(player).canPerform(tickConsumption)) {
                terminate();
                return;
            }
            CPData.get(player).perform(0, tickConsumption);

            double range = 4.0;
            Box box = new Box(
                    player.getX() - range, player.getY() - range, player.getZ() - range,
                    player.getX() + range, player.getY() + range, player.getZ() + range);

            List<Entity> entities = player.getWorld().getOtherEntities(player, box,
                    e -> e.isAlive() && e instanceof ProjectileEntity);

            for (Entity e : entities) {
                if (visited.contains(e)) continue;
                visited.add(e);

                if (!CPData.get(player).canPerform(entConsumption)) continue;
                CPData.get(player).perform(0, entConsumption);

                if (e instanceof FireballEntity fb) {
                    // Kill fireball and aim a new one at look target
                    Vec3d lookPos = getLookPos(20.0);
                    Vec3d eyePos  = player.getEyePos();
                    Vec3d dir     = lookPos.subtract(eyePos).normalize();
                    double speed  = e.getVelocity().length();
                    if (speed < 0.1) speed = 0.5;
                    fb.setVelocity(dir.x * speed, dir.y * speed, dir.z * speed);
                    fb.velocityModified = true;
                    // Mark so it doesn't get reflected again next tick
                } else {
                    reflect(e);
                }

                AbilityData.get(player).addSkillExp(player, skill, 0.0008f);
            }
        }

        private void reflect(Entity e) {
            Vec3d lookPos = getLookPos(20.0);
            Vec3d entityPos = e.getEyePos();
            double speed = e.getVelocity().length();
            if (speed < 0.1) speed = 0.5;
            Vec3d dir = lookPos.subtract(entityPos).normalize();
            e.setVelocity(dir.x * speed, dir.y * speed, dir.z * speed);
            e.velocityModified = true;
        }

        private Vec3d getLookPos(double range) {
            Vec3d start = player.getEyePos();
            Vec3d dir   = player.getRotationVec(1.0f).normalize();
            Vec3d end   = start.add(dir.multiply(range));
            HitResult bhr = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            return bhr.getType() != HitResult.Type.MISS ? bhr.getPos() : end;
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
