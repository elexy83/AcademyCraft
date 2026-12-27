package cn.academy.cyborg;

import cn.academy.ability.SkillDamageSource;
import cn.academy.ability.vanilla.VanillaCategories;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.tag.DamageTypeTags;

/**
 * What short-circuits the cyborg parts (not part of the original mod), those of the players (CyborgData) and the arms of
 * Kuroyoru Umidori: lightning, and the attacks of an Electromaster.
 */
public final class ShortCircuit {

    private ShortCircuit() {}

    public static boolean isElectric(DamageSource s) {
        return s.isIn(DamageTypeTags.IS_LIGHTNING) ||
                s instanceof SkillDamageSource k && k.skill.getCategory() == VanillaCategories.electromaster;
    }

}
