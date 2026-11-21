package cn.academy.ability.vanilla.electromaster.skill;

import net.minecraft.entity.Entity;

class EntityTarget extends Target {

    final Entity target;

    EntityTarget(Entity _t) {
        target = _t;
    }

    @Override
    public void tick() {
        x = target.getX();
        y = target.getY() + target.getStandingEyeHeight();
        z = target.getZ();
    }

    @Override
    public boolean alive() { return !target.isRemoved(); }

}
