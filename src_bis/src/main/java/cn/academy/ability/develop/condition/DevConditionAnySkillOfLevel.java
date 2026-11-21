package cn.academy.ability.develop.condition;

import cn.academy.ability.Skill;
import cn.academy.datapart.AbilityData;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.Resources;
import cn.lambdalib2.util.I18n;
import net.minecraft.util.Identifier;

/**
 * @author WeAthFolD
 */
public class DevConditionAnySkillOfLevel implements IDevCondition {
    
    final int level;

    final Identifier res;

    public DevConditionAnySkillOfLevel(int _level) {
        level = _level;
        res = Resources.getTexture("abilities/condition/any" + level);
    }
    
    @Override
    public boolean accepts(AbilityData data, IDeveloper developer, Skill skill) {
        if(!data.hasCategory())
            return false;

        for(Skill s : data.getCategory().getSkillsOfLevel(level)) {
            if(data.isSkillLearned(s))
                return true;
        }
        return false;
    }

    @Override
    public Identifier getIcon() {
        return res;
    }

    @Override
    public String getHintText() {
        return I18n.format("ac.skill_tree.anyskill", level);
    }

}