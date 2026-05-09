package cn.academy.ability.develop.condition;

import cn.academy.ability.Skill;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.datapart.AbilityData;
import net.minecraft.text.Text;

/** Dev condition: player must have learned at least {@code requiredLevel} skills. */
public class DevConditionAnySkillOfLevel implements IDevCondition {

    private final int requiredLevel;

    public DevConditionAnySkillOfLevel(int requiredLevel) {
        this.requiredLevel = requiredLevel;
    }

    @Override
    public boolean accepts(AbilityData data, IDeveloper dev, Skill skill) {
        if (!data.hasCategory()) return false;
        return data.getLearnedSkillList().size() >= requiredLevel;
    }

    @Override
    public Text getDescription() {
        return Text.translatable("ac.dev.cond.any_skill_lv", requiredLevel);
    }
}
