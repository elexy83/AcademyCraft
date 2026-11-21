package cn.academy.ability.vanilla.mentalout.ai;

import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.TargetPredicate;
import net.minecraft.entity.ai.goal.TrackTargetGoal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.EnumSet;

/**
 * Queen's Guard: the guard attacks whoever attacks its owner and whatever its owner attacks (melee, projectiles and
 * skills), like the TrackOwnerAttackerGoal + AttackWithOwnerGoal of tamed wolves.
 */
public class GuardTargetGoal extends TrackTargetGoal {

    /** A hit of the owner older than this (ticks) is ignored. */
    private static final int HIT_MEMORY = 100;

    private final MindState state;
    private LivingEntity candidate;
    private int lastAttackedTime = Integer.MIN_VALUE;
    private int lastHitSerial = 0;

    public GuardTargetGoal(MobEntity mob, MindState state) {
        super(mob, false);
        this.state = state;
        setControls(EnumSet.of(Control.TARGET));
    }

    private boolean isEnemy(LivingEntity e, PlayerEntity owner) {
        if (e == null || e == mob || e == owner || !e.isAlive() || MentalOutHelper.isAllyOf(e, owner)) {
            return false;
        }
        if (e instanceof PlayerEntity p && !MentalOutHelper.canAffectPlayer(p)) {
            return false;
        }
        return canTrack(e, TargetPredicate.DEFAULT);
    }

    @Override
    public boolean canStart() {
        if (MindControl.isFrozen(mob)) {
            return false;
        }
        PlayerEntity owner = MindControl.findOwner(mob, state);
        if (owner == null) {
            return false;
        }
        // Defend the owner
        LivingEntity attacker = owner.getAttacker();
        if (owner.getLastAttackedTime() != lastAttackedTime && isEnemy(attacker, owner)) {
            candidate = attacker;
            return true;
        }
        // Attack with the owner
        MindControl.HitRecord hit = MindControl.lastHit(owner.getUuid());
        if (hit != null && hit.serial() != lastHitSerial && mob.getWorld().getTime() - hit.time() <= HIT_MEMORY) {
            LivingEntity e = hit.target().get();
            if (isEnemy(e, owner)) {
                candidate = e;
                return true;
            }
        }
        return false;
    }

    @Override
    public void start() {
        PlayerEntity owner = MindControl.findOwner(mob, state);
        if (owner != null) {
            lastAttackedTime = owner.getLastAttackedTime();
            MindControl.HitRecord hit = MindControl.lastHit(owner.getUuid());
            if (hit != null) {
                lastHitSerial = hit.serial();
            }
        }
        MindControl.setTarget(mob, candidate);
        super.start();
    }

}
