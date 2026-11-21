package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.entity.EntityMineRayExpert;
import net.minecraft.entity.Entity;

/**
 * class ExpertMRContextC of MineRayExpert.scala (client only).
 */
@cn.academy.ability.context.RegClientContext(ExpertMRContext.class)
public class ExpertMRContextC extends MRContextC {

    public ExpertMRContextC(ExpertMRContext par) {
        super(par);
    }

    @Override
    protected Entity createRay() {
        return new EntityMineRayExpert(player);
    }

}
