package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.entity.EntityMineRayBasic;
import net.minecraft.entity.Entity;

/**
 * class BasicMRContextC of MineRayBasic.scala (client only).
 */
@cn.academy.ability.context.RegClientContext(BasicMRContext.class)
public class BasicMRContextC extends MRContextC {

    public BasicMRContextC(BasicMRContext par) {
        super(par);
    }

    @Override
    protected Entity createRay() {
        return new EntityMineRayBasic(player);
    }

}
