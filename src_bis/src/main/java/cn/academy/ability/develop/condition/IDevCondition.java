package cn.academy.ability.develop.condition;

import cn.academy.ability.Skill;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.datapart.AbilityData;
import net.minecraft.text.Text;

/**
 * A condition that must be satisfied before a skill can be learned in the developer.
 */
public interface IDevCondition {

    /** Returns true if this condition is satisfied for the given context. */
    boolean accepts(AbilityData data, IDeveloper dev, Skill skill);

    /** Human-readable description shown in the Skill Tree UI. */
    Text getDescription();
}
