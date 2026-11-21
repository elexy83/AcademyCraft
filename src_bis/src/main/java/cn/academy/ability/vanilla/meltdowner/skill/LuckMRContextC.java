package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.entity.EntityMineRayLuck;
import net.minecraft.entity.Entity;

/**
 * class LuckMRContextC of MineRayLuck.scala (client only).
 */
@cn.academy.ability.context.RegClientContext(LuckMRContext.class)
public class LuckMRContextC extends MRContextC {

    public LuckMRContextC(LuckMRContext par) {
        super(par);
    }

    @Override
    protected Entity createRay() {
        return new EntityMineRayLuck(player);
    }

}
