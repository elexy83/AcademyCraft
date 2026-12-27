package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;

/**
 * Enchanted Alloy (Liquid Shadow, level 5, passive): the liquid metal carries enchantments: Sharpness (sword, clones),
 * Fortune (pickaxe), Punch (javelin, disc), Density / Breach / Wind Burst (hammer), Protection (armor), Power (spike
 * rain). Levels grow with its experience (LSHelper#alloyLevel); it progresses when it changes a skill.
 */
public class EnchantedAlloy extends Skill {

    public static final EnchantedAlloy INSTANCE = new EnchantedAlloy();

    private EnchantedAlloy() {
        super("enchanted_alloy", 5);
        canControl = false;
    }

}
