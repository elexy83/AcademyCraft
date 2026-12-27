package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.function.Predicate;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.ThunderBolt.*;
import static cn.lambdalib2.util.MathUtils.*;

public class ThunderBoltContext extends Context<ThunderBolt> {

    public static final String MSG_PERFORM = "perform";

    private final float exp = ctx.getSkillExp();
    private final float aoeDamage = lerpf(6, 15, exp);
    private final float damage = lerpf(10, 25, exp);
    private float getExpIncr(boolean effective) { return effective ? 0.005f : 0.003f; }

    public ThunderBoltContext(PlayerEntity p) {
        super(p, ThunderBolt.INSTANCE);
    }

    private boolean consume() {
        float overload = lerpf(50, 27, exp);
        int cp = (int) lerp(280, 420, exp);
        return ctx.consume(overload, cp);
    }

    @Listener(channel=MSG_KEYDOWN, side={Side.CLIENT})
    private void l_onKeyDown() {
        sendToServer(MSG_PERFORM);
    }

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    private void s_perform() {
        if(consume()) {
            AttackData ad = getAttackData();

            sendToClient(MSG_PERFORM, ad);

            boolean effective = false;

            if(ad.target != null) {
                effective = true;
                EMDamageHelper.attack(ctx, ad.target, damage);
                if(exp > 0.2 && RandUtils.ranged(0, 1) < 0.8 && ad.target instanceof LivingEntity &&
                        !VecReflection.reflects(ad.target)) { // port fix: not through a Vector Reflection
                    ((LivingEntity) ad.target).addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 3));
                }
            }

            for (Entity e : ad.aoes) {
                effective = true;
                EMDamageHelper.attack(ctx, e, aoeDamage);

                // (the slowness goes to the main target, like in the original)
                if (exp > 0.2 && RandUtils.ranged(0, 1) < 0.8 && ad.target instanceof LivingEntity &&
                        !VecReflection.reflects(ad.target)) {
                    ((LivingEntity) ad.target).addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 3));
                }
            }

            ctx.addSkillExp(getExpIncr(effective));

            ctx.setCooldown((int) lerpf(120, 50, exp));
        }
        terminate();
    }

    public AttackData getAttackData() {
        RayTraceResult result = Raytrace.traceLiving(player, RANGE);
        Vec3d end = null;
        if(result == null) {
            end = VecUtils.lookingPos(player, RANGE);
        } else {
            end = result.hitVec;
            if(result.typeOfHit == RayTraceResult.Type.ENTITY) {
                end = end.add(0, result.entityHit.getStandingEyeHeight(), 0);
            }
        }

        boolean hitEntity = !(result == null || result.entityHit == null);
        Predicate<Entity> exclusion = !hitEntity ? EntitySelectors.exclude(player) : EntitySelectors.exclude(player, result.entityHit);
        Entity target = hitEntity ? result.entityHit : null;
        List<Entity> aoes = WorldUtils.getEntities(
            player.getWorld(), end.x, end.y, end.z,
            AOE_RANGE, EntitySelectors.living().and(exclusion));

        AttackData ad = new AttackData();
        ad.aoes = aoes;
        ad.target = target;
        ad.point = end;
        return ad;
    }

}
