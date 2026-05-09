package cn.academy.ability.develop.condition;

import cn.academy.ability.Skill;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.datapart.AbilityData;
import net.minecraft.text.Text;

/** Dev condition: player level must be >= the skill's required level. */
public class DevConditionLevel implements IDevCondition {

    @Override
    public boolean accepts(AbilityData data, IDeveloper dev, Skill skill) {
        return data.hasCategory() && data.getLevel() >= skill.getLevel();
    }

    @Override
    public Text getDescription() {
        return Text.translatable("ac.dev.cond.level");
    }
}
