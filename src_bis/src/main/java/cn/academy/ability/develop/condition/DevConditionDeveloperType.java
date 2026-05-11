package cn.academy.ability.develop.condition;

import cn.academy.ability.Skill;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.datapart.AbilityData;
import net.minecraft.text.Text;

/** Dev condition: the developer tier must be at least the required tier. */
public class DevConditionDeveloperType implements IDevCondition {

    private final DeveloperType required;

    public DevConditionDeveloperType(DeveloperType required) {
        this.required = required;
    }

    @Override
    public boolean accepts(AbilityData data, IDeveloper dev, Skill skill) {
        return dev.getDeveloperType().ordinal() >= required.ordinal();
    }

    @Override
    public Text getDescription() {
        return Text.translatable("ac.dev.cond.type." + required.name().toLowerCase());
    }

    public DeveloperType getRequired() { return required; }
}
