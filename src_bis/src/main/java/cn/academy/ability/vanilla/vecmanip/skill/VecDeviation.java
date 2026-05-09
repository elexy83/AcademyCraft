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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Vec Deviation — VecManip level 2.
 * Toggle: while active, stops nearby projectiles each tick and drains CP.
 *
 * Port of VecDeviation.scala (Forge 1.12.2).
 * Simplified: EntityAffection difficulty system replaced with flat per-entity cost;
 *   incoming damage reduction not ported (requires event hooks outside this context).
 *
 * Parameters:
 *   tickConsumption  = lerp(13, 5, exp)  — CP drained per tick to stay active
 *   entityConsumption = lerp(15, 12, exp) — CP per stopped projectile
 *   range            = 5 blocks
 */
public class VecDeviation extends Skill {

    public static final VecDeviation INSTANCE = new VecDeviation();

    private VecDeviation() { super("vec_deviation", 2); }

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
                    current[0] = new VDContext(getPlayer(), (VecDeviation) self);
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

    public static class VDContext extends Context<VecDeviation> {

        private final Set<Entity> visited = new HashSet<>();

        public VDContext(PlayerEntity p, VecDeviation s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_TICK, args -> { if (!isRemote()) s_tick(); });
        }

        private void s_tick() {
            float exp             = AbilityData.get(player).getSkillExp(skill);
            float tickConsumption = lerp(13, 5, exp);
            float entConsumption  = lerp(15, 12, exp);

            if (!CPData.get(player).canPerform(tickConsumption)) {
                terminate();
                return;
            }
            CPData.get(player).perform(0, tickConsumption);

            double range = 5.0;
            Box box = new Box(
                    player.getX() - range, player.getY() - range, player.getZ() - range,
                    player.getX() + range, player.getY() + range, player.getZ() + range);

            List<Entity> entities = player.getWorld().getOtherEntities(player, box,
                    e -> e.isAlive() && e instanceof ProjectileEntity);

            for (Entity e : entities) {
                if (visited.contains(e)) continue;
                visited.add(e);

                if (e instanceof FireballEntity fb) {
                    // Large/small fireball: kill it
                    fb.discard();
                } else {
                    // Arrow or other projectile: stop in place
                    e.setVelocity(Vec3d.ZERO);
                    e.velocityModified = true;
                }

                CPData.get(player).perform(0, entConsumption);
                AbilityData.get(player).addSkillExp(player, skill, 0.001f);
            }
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
