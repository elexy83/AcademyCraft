package cn.academy.ability;

import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.List;

/**
 * Convenience wrapper for skill logic: exposes CP, cooldown, damage helpers,
 * and skill-exp methods on a (player, skill) pair.
 *
 * Port notes:
 * - CalcEvent system not yet ported — damage scale applied from skill settings only.
 * - AbilityPipeline block-break checks not yet ported — always returns true.
 * - attackReflect: ReflectEvent not yet ported — always does normal attack.
 * - ACConfig global damage scale not yet ported — uses 1.0f.
 */
public class AbilityContext {

    public static AbilityContext of(PlayerEntity player, Skill skill) {
        return new AbilityContext(player, skill);
    }

    public final PlayerEntity player;
    public final Skill skill;

    public final AbilityData aData;
    public final CPData cpData;
    public final CooldownData cdData;

    private AbilityContext(PlayerEntity p, Skill s) {
        player = p;
        skill  = s;
        aData  = AbilityData.get(p);
        cpData = CPData.get(p);
        cdData = CooldownData.of(p);
    }

    // ---- Damage ----

    public void attack(Entity target, float damage) {
        float finalDamage = getFinalDamage(target, damage);
        if (finalDamage > 0 && canAttack(target))
            target.damage(new SkillDamageSource((ServerWorld) player.getWorld(), player, skill), finalDamage);
    }

    public void attackIgnoreArmor(Entity target, float damage) {
        float finalDamage = getFinalDamage(target, damage);
        if (finalDamage > 0 && canAttack(target)) {
            // 1.21: DamageType with bypasses_armor tag needed for true armor bypass.
            // For now, uses normal damage — TODO: register SkillDamageType with bypasses_armor.
            target.damage(new SkillDamageSource((ServerWorld) player.getWorld(), player, skill), finalDamage);
        }
    }

    /** Attempts a reflectable attack. If the target reflects, reflectCallback runs instead. */
    public void attackReflect(Entity target, float damage, Runnable reflectCallback) {
        if (new cn.academy.event.ability.ReflectEvent(target).dispatch()) {
            if (reflectCallback != null) reflectCallback.run();
        } else {
            attack(target, damage);
        }
    }

    public boolean canAttack(Entity entity) {
        // Item frames and paintings are decoration — only hit if block-break allowed.
        if (entity instanceof ItemFrameEntity || entity instanceof AbstractDecorationEntity)
            return canBreakBlock(entity.getWorld());
        // Check AbilityPipeline
        if (entity instanceof PlayerEntity && !AbilityPipeline.canAttackPlayer())
            return false;
        return true;
    }

    /** AoE damage centered at (x,y,z) within range, linear falloff. */
    public void attackRange(double x, double y, double z, double range,
                            float damage, java.util.function.Predicate<Entity> selector) {
        World world = player.getWorld();
        Box box = new Box(x - range, y - range, z - range, x + range, y + range, z + range);
        List<Entity> targets = world.getOtherEntities(player, box, selector::test);
        for (Entity ent : targets) {
            double dist = Math.sqrt((x - ent.getX()) * (x - ent.getX())
                    + (y - ent.getY()) * (y - ent.getY())
                    + (z - ent.getZ()) * (z - ent.getZ()));
            float factor = 1.0f - Math.min(1.0f, (float)(dist / range));
            attack(ent, damage * factor);
        }
    }

    // ---- CP / Overload ----

    public boolean canConsumeCP(float cp) {
        return cpData.canPerform(player, skill.getCPConsumeSpeed() * cp);
    }

    /** Consume overload+CP. Returns false and does nothing if insufficient. */
    public boolean consume(float overload, float cp) {
        return cpData.perform(player,
                skill.getOverloadConsumeSpeed() * overload,
                skill.getCPConsumeSpeed() * cp);
    }

    public void consumeWithForce(float overload, float cp) {
        cpData.performWithForce(player,
                skill.getOverloadConsumeSpeed() * overload,
                skill.getCPConsumeSpeed() * cp);
    }

    // ---- Skill exp / cooldown ----

    public float getSkillExp() {
        return aData.getSkillExp(skill);
    }

    public void addSkillExp(float amt) {
        aData.addSkillExp(player, skill, skill.getExpIncrSpeed() * amt);
    }

    public void setCooldown(int ticks) {
        cdData.set(skill, ticks);
    }

    // ---- Block-break permission ----

    public boolean canBreakBlock(World world) {
        return skill.shouldDestroyBlocks() && AbilityPipeline.canBreakBlock(world);
    }

    // ---- Internals ----

    private float getFinalDamage(Entity target, float damage) {
        float initial = skill.getDamageScale() * damage;
        return new cn.academy.event.ability.CalcEvent.SkillAttack(player, skill, target, initial).calc();
    }

    // Helper for skill logic: get ServerWorld (asserts server-side).
    private ServerWorld serverWorld() {
        return (ServerWorld) player.getWorld();
    }
}
