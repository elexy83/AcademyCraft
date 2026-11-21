package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.mixin.PersistentProjectileEntityAccessor;
import net.minecraft.entity.projectile.PersistentProjectileEntity;

/**
 * object VMSkillHelper (and class ExtArrow) of VMSkillHelper.scala.
 */
public final class VMSkillHelper {

    private VMSkillHelper() {}

    /** ExtArrow#isInGround: EntityArrow#inGround of 1.12 */
    public static boolean isInGround(PersistentProjectileEntity arrow) {
        return ((PersistentProjectileEntityAccessor) arrow).ac$isInGround();
    }

}
