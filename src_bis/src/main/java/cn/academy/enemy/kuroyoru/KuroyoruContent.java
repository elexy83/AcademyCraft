package cn.academy.enemy.kuroyoru;

import cn.academy.ACItems;
import cn.academy.enemy.RareAppearances;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * Kuroyoru Umidori (not part of the original mod): her registration, her spawn egg, her rare appearances. Spec:
 * KUROYORU_UMIDORI.md. What she leaves behind her: cn.academy.cyborg.
 */
public final class KuroyoruContent {

    private KuroyoruContent() {}

    /**
     * Every minute, for each player (any dimension), one chance in SPAWN_CHANCE that she appears near him, if she isn't
     * already somewhere (only one of her).
     */
    public static final int SPAWN_CHANCE = 150;

    public static final SpawnEggItem SPAWN_EGG = new SpawnEggItem(ACEntities.KUROYORU, 0x3C3C46, 0xE8C93E, new Item.Settings());

    public static void register() {
        ACItems.registerExtra("kuroyoru_umidori_spawn_egg", SPAWN_EGG);
        FabricDefaultAttributeRegistry.register(ACEntities.KUROYORU, EntityKuroyoru.createAttributes());
    }

    /** Her rare appearances; the entity types must be registered first (ACEntities.register). */
    public static void registerEvents() {
        ServerTickEvents.END_WORLD_TICK.register(w -> RareAppearances.tick(w, 900, SPAWN_CHANCE, EntityKuroyoru.ID,
                KuroyoruContent::spawnNear));
    }

    /** Alone, 24 to 48 blocks from the player, on any ground: day or night, outside or in a cave, any dimension. */
    public static boolean spawnNear(ServerWorld w, PlayerEntity p) {
        for (int tries = 0; tries < 24; ++tries) {
            BlockPos at = RareAppearances.findPlace(w, p, 24, 48);
            if (at == null) {
                continue;
            }
            EntityKuroyoru k = ACEntities.KUROYORU.create(w);
            if (k == null) {
                return false;
            }
            k.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, w.random.nextFloat() * 360, 0);
            if (!w.isSpaceEmpty(k)) {
                continue;
            }
            k.initialize(w, w.getLocalDifficulty(at), SpawnReason.EVENT, null);
            w.spawnEntity(k);
            return true;
        }
        return false;
    }

}
