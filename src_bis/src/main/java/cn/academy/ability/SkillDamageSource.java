package cn.academy.ability;

import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.Registry;

/**
 * Damage source for ability skills.
 *
 * Port notes:
 * - Forge 1.12: extended DamageSource directly.
 * - Fabric 1.21: DamageSource wraps a DamageType registry entry.
 *   We use the vanilla "playerAttack" damage type as a base so armor/enchants apply normally.
 *   TODO: register a custom "academy:skill" DamageType for fine-grained control (e.g., bypasses_armor).
 */
public class SkillDamageSource extends DamageSource {

    public final PlayerEntity attacker;
    public final Skill skill;

    public SkillDamageSource(ServerWorld world, PlayerEntity attacker, Skill skill) {
        super(world.getRegistryManager()
                        .get(RegistryKeys.DAMAGE_TYPE)
                        .entryOf(net.minecraft.entity.damage.DamageTypes.PLAYER_ATTACK),
                attacker, attacker);
        this.attacker = attacker;
        this.skill = skill;
    }
}
