package cn.academy.ability;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Damage dealt by a player's skill (EntityDamageSource "ac_skill" in the original).
 * The damage type is defined in data/academy/damage_type/ac_skill.json.
 */
public class SkillDamageSource extends DamageSource {

    public static final RegistryKey<DamageType> AC_SKILL =
            RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of("academy", "ac_skill"));
    public static final RegistryKey<DamageType> AC_SKILL_BYPASS_ARMOR =
            RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of("academy", "ac_skill_bypass_armor"));

    public final Skill skill;

    public SkillDamageSource(PlayerEntity player, Skill skill) {
        this(player, skill, AC_SKILL);
    }

    protected SkillDamageSource(PlayerEntity player, Skill skill, RegistryKey<DamageType> type) {
        super(entry(player, type), player);
        this.skill = skill;
    }

    private static RegistryEntry<DamageType> entry(PlayerEntity player, RegistryKey<DamageType> type) {
        return player.getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(type);
    }

    /**
     * Equivalent of 1.12's DamageSource#setDamageBypassesArmor() for this source.
     */
    public SkillDamageSource setDamageBypassesArmor() {
        return new SkillDamageSource((PlayerEntity) getAttacker(), skill, AC_SKILL_BYPASS_ARMOR);
    }

    // Chat display
    @Override
    public Text getDeathMessage(LivingEntity target) {
        return Text.translatable("death.attack.ac_skill",
                target.getDisplayName(),
                getAttacker().getDisplayName(),
                Text.translatable(skill.getNameTranslationKey()));
    }

}
