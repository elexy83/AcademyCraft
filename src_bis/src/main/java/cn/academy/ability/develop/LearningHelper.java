package cn.academy.ability.develop;

import cn.academy.ability.Skill;
import cn.academy.ability.develop.condition.IDevCondition;
import cn.academy.datapart.AbilityData;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Utility methods for skill development logic.
 * Available on both client and server.
 *
 * Port of LearningHelper.java (Forge 1.12.2).
 */
public final class LearningHelper {

    private LearningHelper() {}

    /**
     * True if the player can currently level up (or gain a category if they have none).
     */
    public static boolean canLevelUp(DeveloperType type, AbilityData data) {
        return !data.hasCategory() || data.canLevelUp();
    }

    /**
     * A skill is "potentially learnable" when it should appear on the skill tree UI.
     * This includes already-learned skills and skills whose parent is already learned.
     */
    public static boolean canBePotentiallyLearned(AbilityData data, Skill skill) {
        return data.getLevel() >= skill.getLevel()
                || data.isSkillLearned(skill)
                || (skill.getParent() == null || data.isSkillLearned(skill.getParent()));
    }

    /**
     * True if all learning conditions for the skill pass.
     */
    public static boolean canLearn(AbilityData data, IDeveloper dev, Skill skill) {
        if (data.isSkillLearned(skill)) return false;
        for (IDevCondition cond : skill.getDevConditions()) {
            if (!cond.accepts(data, dev, skill)) return false;
        }
        return true;
    }

    /**
     * Total CP cost to learn or level-up (stims × CPS from developer type).
     */
    public static double getLearnCost(DeveloperType type, int stims) {
        return type.getCPS() * stims;
    }

    /**
     * CP cost for a level-up action: 5×(level+1) stimulations.
     */
    public static double getLevelUpCost(DeveloperType type, AbilityData data) {
        int stims = 5 * (data.getLevel() + 1);
        return getLearnCost(type, stims);
    }
}
