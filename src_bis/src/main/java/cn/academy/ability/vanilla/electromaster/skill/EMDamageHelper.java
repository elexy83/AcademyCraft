package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.mixin.CreeperEntityAccessor;
import cn.lambdalib2.util.RandUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.mob.CreeperEntity;

class EMDamageHelper {

    public static TrackedData<Boolean> CREEPER_PWOERED = null;
    /**
     * TODO maybe a event will be better.
     * Attack with a change to generate a high-voltage creeper.
     */
    static void attack(AbilityContext ctx, Entity target, float dmg) {
        ctx.attack(target, dmg);
        if(target instanceof CreeperEntity) {
            if(RandUtils.nextFloat() < 0.3f) {
                if(CREEPER_PWOERED==null) {
                    // EntityCreeper.POWERED (read by reflection in 1.12)
                    CREEPER_PWOERED = CreeperEntityAccessor.ac$getCharged();
                }
                // Set the creeper to be powered
                target.getDataTracker().set(CREEPER_PWOERED, true);
            }
        }
    }

}
