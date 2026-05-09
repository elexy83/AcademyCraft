package cn.academy.ability.develop.condition;

import cn.academy.ability.Skill;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.datapart.AbilityData;
import net.minecraft.text.Text;

/** Dev condition: a parent skill must be learned and have the required experience. */
public class DevConditionDep implements IDevCondition {

    private final Skill parent;
    private final float requiredExp;

    public DevConditionDep(Skill parent, float requiredExp) {
        this.parent = parent;
        this.requiredExp = requiredExp;
    }

    @Override
    public boolean accepts(AbilityData data, IDeveloper dev, Skill skill) {
        if (!data.isSkillLearned(parent)) return false;
        return requiredExp <= 0 || data.getSkillExp(parent) >= requiredExp;
    }

    @Override
    public Text getDescription() {
        return Text.translatable("ac.dev.cond.dep", parent.getDisplayName(), requiredExp);
    }

    public Skill getParent()       { return parent; }
    public float getRequiredExp()  { return requiredExp; }
}
