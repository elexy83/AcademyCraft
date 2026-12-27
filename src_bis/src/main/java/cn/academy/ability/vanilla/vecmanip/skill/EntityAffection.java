package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ACConfig;
import cn.lambdalib2.util.ForgeEntityData;
import com.typesafe.config.Config;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MarkerEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Handles entity affection of VecDeviation and VecReflection.
 * <p>
 * object EntityAffection of EntityAffection.scala. 1.21 has no entity class by name: a named entry matches the entities
 * of that entity type (1.12's class matched its subclasses too). "living" is LivingEntity, "mob" is HostileEntity
 * (EntityMob of 1.12). Names are lowercased (1.12 ResourceLocation) and the 1.12 vanilla names renamed since then
 * (e.g. "xp_bottle", excluded by the default config) are mapped to the 1.21 ones.
 * Kept from the original: only the first valid entry of "difficulties" is used (find).
 */
public final class EntityAffection {

    private EntityAffection() {}

    public interface AffectInfo {}

    public record Excluded() implements AffectInfo {}

    public record Affected(float difficulty) implements AffectInfo {}

    /**
     * Port addition: an entity of the added content that VecManip doesn't move (Vector Reflection, Vector Deviation):
     * what isn't a projectile (a typhoon, a wall of flames) and Dark Matter's sphere (matter it can't compute).
     */
    public interface Unaffected {}

    private record Difficulty(EntityType<?> type, float difficulty) {}

    /** 1.12 vanilla entity names renamed by the 1.13 flattening (and 1.16) */
    private static final Map<String, String> LEGACY_NAMES = Map.ofEntries(
        Map.entry("xp_bottle", "experience_bottle"),
        Map.entry("xp_orb", "experience_orb"),
        Map.entry("fireworks_rocket", "firework_rocket"),
        Map.entry("ender_crystal", "end_crystal"),
        Map.entry("eye_of_ender_signal", "eye_of_ender"),
        Map.entry("evocation_fangs", "evoker_fangs"),
        Map.entry("leashknot", "leash_knot"),
        Map.entry("commandblock_minecart", "command_block_minecart"),
        Map.entry("snowman", "snow_golem"),
        Map.entry("villager_golem", "iron_golem"),
        Map.entry("evocation_illager", "evoker"),
        Map.entry("vindication_illager", "vindicator"),
        Map.entry("illusion_illager", "illusioner"),
        Map.entry("zombie_pigman", "zombified_piglin"));

    private static List<Difficulty> entityData;
    private static List<Predicate<Entity>> excluded;

    private static void load() {
        if (entityData != null) {
            return;
        }
        Config cfg = ACConfig.instance().getConfig(
            "ac.ability.category.vecmanip.common.affected_entities");

        List<Difficulty> data = new ArrayList<>();
        for (Config elem : cfg.getConfigList("difficulties")) {
            EntityType<?> type = resolveType(elem.getString("name"));
            if (type != null) {
                // .find { case (klass, _) => klass != null }.toList
                data.add(new Difficulty(type, (float) elem.getDouble("difficulty")));
                break;
            }
        }

        List<Predicate<Entity>> excl = new ArrayList<>();
        for (String key : cfg.getStringList("excluded")) {
            if (key.equalsIgnoreCase("living")) {
                excl.add(e -> e instanceof LivingEntity);
            } else if (key.equalsIgnoreCase("mob")) {
                excl.add(e -> e instanceof HostileEntity);
            } else {
                EntityType<?> type = resolveType(key);
                if (type != null) {
                    excl.add(e -> e.getType() == type);
                }
            }
        }

        entityData = data;
        excluded = excl;
    }

    /** EntityList.getClass(new ResourceLocation(name)) of 1.12 */
    private static EntityType<?> resolveType(String name) {
        Identifier id = Identifier.tryParse(name.toLowerCase(Locale.ROOT));
        if (id == null) {
            return null;
        }
        if (id.getNamespace().equals("minecraft") && LEGACY_NAMES.containsKey(id.getPath())) {
            id = Identifier.ofVanilla(LEGACY_NAMES.get(id.getPath()));
        }
        return Registries.ENTITY_TYPE.getOrEmpty(id).orElse(null);
    }

    public static AffectInfo getAffectInfo(Entity entity) {
        load();
        // Port addition: the entities above, and the technical entities of 1.21 (displays, interactions, markers),
        // which never move and would each cost the CP of a deflection (a marker is not even known to the clients)
        if (entity instanceof Unaffected || entity instanceof DisplayEntity || entity instanceof InteractionEntity ||
                entity instanceof MarkerEntity) {
            return new Excluded();
        }
        for (Predicate<Entity> e : excluded) {
            if (e.test(entity)) {
                return new Excluded();
            }
        }
        for (Difficulty d : entityData) {
            if (entity.getType() == d.type()) {
                return new Affected(d.difficulty());
            }
        }
        return new Affected(1);
    }

    public static void mark(Entity targ) {
        ForgeEntityData.get(targ).putBoolean("ac_vm_deviated", true);
    }

    public static boolean isMarked(Entity targ) {
        return ForgeEntityData.get(targ).getBoolean("ac_vm_deviated");
    }

}
