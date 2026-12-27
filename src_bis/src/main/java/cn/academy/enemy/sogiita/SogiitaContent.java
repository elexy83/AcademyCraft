package cn.academy.enemy.sogiita;

import cn.academy.ACItems;
import cn.academy.enemy.EntityPoweredSuit;
import cn.academy.enemy.RareAppearances;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

/**
 * Sogiita Gunha (not part of the original mod): his registration, his spawn egg, his colored particles, his sounds, and
 * his rare appearances. Spec: SOGIITA_GUNHA.md.
 */
public final class SogiitaContent {

    private SogiitaContent() {}

    /**
     * Every minute, for each player (any dimension), one chance in SPAWN_CHANCE that he appears near him, if he isn't
     * already somewhere (only one of him).
     */
    public static final int SPAWN_CHANCE = 150;

    public static final SpawnEggItem SPAWN_EGG = new SpawnEggItem(ACEntities.SOGIITA, 0xF2F2F2, 0xD21C22, new Item.Settings());

    public static void register() {
        ACItems.registerExtra("sogiita_gunha_spawn_egg", SPAWN_EGG);
        FabricDefaultAttributeRegistry.register(ACEntities.SOGIITA, EntitySogiita.createAttributes());
        GunhaParticles.register();
        SogiitaSounds.register();
    }

    /** His rare appearances; the entity types must be registered first (ACEntities.register). */
    public static void registerEvents() {
        ServerTickEvents.END_WORLD_TICK.register(w -> RareAppearances.tick(w, 600, SPAWN_CHANCE, "sogiita",
                SogiitaContent::spawnNear));
    }

    /**
     * Sogiita Gunha and the squad of HsPS-15 he is fighting (4 to 6), 24 to 48 blocks from the player, on any ground:
     * day or night, outside or in a cave, any dimension.
     */
    public static boolean spawnNear(ServerWorld w, PlayerEntity p) {
        Random r = w.random;
        for (int tries = 0; tries < 24; ++tries) {
            BlockPos at = RareAppearances.findPlace(w, p, 24, 48);
            if (at == null) {
                continue;
            }
            EntitySogiita s = ACEntities.SOGIITA.create(w);
            if (s == null) {
                return false;
            }
            s.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360, 0);
            if (!w.isSpaceEmpty(s)) {
                continue;
            }
            s.initialize(w, w.getLocalDifficulty(at), SpawnReason.EVENT, null);
            w.spawnEntity(s);
            spawnEscort(w, s);
            return true;
        }
        return false;
    }

    /** The squad of HsPS-15 (4 to 6) he is fighting, around him (also when he comes out of a spawn egg). */
    public static void spawnEscort(ServerWorld w, EntitySogiita s) {
        Random r = w.random;
        BlockPos at = s.getBlockPos();
        int n = 4 + r.nextInt(3);
        EntityData squad = null;
        EntityPoweredSuit first = null;
        for (int i = 0, made = 0; i < n * 3 && made < n; ++i) {
            double sa = r.nextDouble() * Math.PI * 2, sd = 4 + r.nextDouble() * 4;
            BlockPos sp = RareAppearances.findGround(w, BlockPos.ofFloored(at.getX() + 0.5 + Math.cos(sa) * sd, at.getY(),
                    at.getZ() + 0.5 + Math.sin(sa) * sd), 4);
            if (sp == null) {
                continue;
            }
            EntityPoweredSuit suit = ACEntities.POWERED_SUIT.create(w);
            if (suit == null) {
                break;
            }
            suit.refreshPositionAndAngles(sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, r.nextFloat() * 360, 0);
            if (!w.isSpaceEmpty(suit)) {
                continue;
            }
            squad = suit.initialize(w, w.getLocalDifficulty(sp), SpawnReason.EVENT, squad);
            suit.setPersistent();
            suit.setTarget(s);
            w.spawnEntity(suit);
            ++made;
            if (first == null) {
                first = suit;
            }
        }
        if (first != null) {
            s.setTarget(first);
        }
    }

}
