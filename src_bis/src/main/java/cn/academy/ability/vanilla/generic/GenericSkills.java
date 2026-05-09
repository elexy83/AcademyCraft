package cn.academy.ability.vanilla.generic;

import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.develop.condition.DevConditionAnySkillOfLevel;
import cn.academy.datapart.AbilityData;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Generic (cross-category) passive skills added to every ability category.
 *
 * Port of VanillaCategories.addGenericSkills() (Forge 1.12.2).
 * CalcEvent replaced with direct bonus methods queried by CPData.
 *
 * Skills:
 *   BrainCourse         (lv3) — +1000 maxCP
 *   BrainCourseAdvanced (lv4) — +1500 maxCP, +100 maxOverload
 *   MindCourse          (lv5) — ×1.2 CP recovery speed
 */
public final class GenericSkills {

    // ---- Skill instances (created fresh per category in addTo()) ----

    private GenericSkills() {}

    public static void addTo(Category category) {
        Skill bc  = new SkillBrainCourse();
        Skill bca = new SkillBrainCourseAdvanced();
        Skill mc  = new SkillMindCourse();

        bc.setPosition(30, 110);
        bca.setPosition(115, 110);
        mc.setPosition(205, 110);

        category.addSkill(bc);
        category.addSkill(bca);
        category.addSkill(mc);

        bc.addDevCondition(new DevConditionAnySkillOfLevel(3));

        bca.setParent(bc);
        bca.addDevCondition(new DevConditionAnySkillOfLevel(4));

        mc.setParent(bca);
        mc.addDevCondition(new DevConditionAnySkillOfLevel(5));
    }

    // ---- Bonus queries called by CPData ----

    /** Returns the addMaxCP bonus from learned generic skills. */
    public static float getBonusMaxCP(PlayerEntity player) {
        AbilityData ad = AbilityData.get(player);
        if (!ad.hasCategory()) return 0;
        float bonus = 0;
        for (Skill s : ad.getLearnedSkillList()) {
            if (s instanceof SkillBrainCourse)         bonus += 1000;
            if (s instanceof SkillBrainCourseAdvanced) bonus += 1500;
        }
        return bonus;
    }

    /** Returns the addMaxOverload bonus from learned generic skills. */
    public static float getBonusMaxOverload(PlayerEntity player) {
        AbilityData ad = AbilityData.get(player);
        if (!ad.hasCategory()) return 0;
        float bonus = 0;
        for (Skill s : ad.getLearnedSkillList()) {
            if (s instanceof SkillBrainCourseAdvanced) bonus += 100;
        }
        return bonus;
    }

    /** Returns the CP recovery speed multiplier from learned generic skills. */
    public static float getCPRecoverMultiplier(PlayerEntity player) {
        AbilityData ad = AbilityData.get(player);
        if (!ad.hasCategory()) return 1.0f;
        for (Skill s : ad.getLearnedSkillList()) {
            if (s instanceof SkillMindCourse) return 1.2f;
        }
        return 1.0f;
    }

    // ---- Inner skill classes ----

    public static class SkillBrainCourse extends Skill {
        public SkillBrainCourse() {
            super("brain_course", 3);
            this.canControl = false;
            this.isGeneric = true;
        }
    }

    public static class SkillBrainCourseAdvanced extends Skill {
        public SkillBrainCourseAdvanced() {
            super("brain_course_advanced", 4);
            this.canControl = false;
            this.isGeneric = true;
        }
    }

    public static class SkillMindCourse extends Skill {
        public SkillMindCourse() {
            super("mind_course", 5);
            this.canControl = false;
            this.isGeneric = true;
        }
    }
}
