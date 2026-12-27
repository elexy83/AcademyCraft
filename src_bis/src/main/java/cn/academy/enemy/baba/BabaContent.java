package cn.academy.enemy.baba;

import cn.academy.ACBlocks;
import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.assembly.AssemblyContent;
import cn.academy.enemy.baba.world.BabaHideoutPiece;
import cn.academy.enemy.baba.world.BabaHideoutStructure;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;


/**
 * Baba Yoshio's content (not part of the original mod, spec BABA_YOSHIO.md): the Type: Great Dane (wild packs, and
 * the ones built by the players), the Type: Mantis (the boss of his hideouts), Baba himself, the tracker leading to a
 * hideout, the blueprint of the Great Dane, the hideout's structure and the blocks of his truck (unbreakable).
 */
public final class BabaContent {

    private BabaContent() {}

    public static final TagKey<Structure> HIDEOUTS = TagKey.of(RegistryKeys.STRUCTURE, AcademyCraft.id("baba_hideouts"));
    public static final StructureType<BabaHideoutStructure> HIDEOUT_TYPE = () -> BabaHideoutStructure.CODEC;
    public static final StructurePieceType HIDEOUT_PIECE = (StructurePieceType.Simple) BabaHideoutPiece::new;

    // ---- the truck (unbreakable)
    public static final Block TRUCK_HULL = truckBlock(MapColor.WHITE, 0);
    public static final Block TRUCK_PANEL = truckBlock(MapColor.GRAY, 0);
    public static final Block TRUCK_DOOR = truckBlock(MapColor.WHITE, 0);
    public static final Block MONITOR_WALL = truckBlock(MapColor.BLACK, 6);
    public static final Block NEON_PANEL = truckBlock(MapColor.GREEN, 13);

    // ---- items
    public static final ItemBabaTracker TRACKER = new ItemBabaTracker();
    /** The plan of the Great Dane, for the Precision Assembly Unit. */
    public static final Item BLUEPRINT = AssemblyContent.DANE_PLAN;
    public static final ItemGreatDane GREAT_DANE = new ItemGreatDane();
    public static final SpawnEggItem GREAT_DANE_SPAWN_EGG =
            new SpawnEggItem(ACEntities.GREAT_DANE, 0xC9CDD3, 0x1E2C6E, new Item.Settings());
    public static final SpawnEggItem MANTIS_SPAWN_EGG =
            new SpawnEggItem(ACEntities.MANTIS, 0x33363D, 0x45F0D2, new Item.Settings());
    public static final SpawnEggItem BABA_SPAWN_EGG =
            new SpawnEggItem(ACEntities.BABA, 0x2B3A67, 0xC9A27A, new Item.Settings());

    private static Block truckBlock(MapColor color, int light) {
        return new Block(AbstractBlock.Settings.create().mapColor(color).strength(-1.0f, 3600000.0f).dropsNothing()
                .sounds(BlockSoundGroup.METAL).allowsSpawning(Blocks::never).luminance(s -> light));
    }

    public static void register() {
        for (Object[] b : new Object[][] { { "truck_hull", TRUCK_HULL }, { "truck_panel", TRUCK_PANEL },
                { "truck_door", TRUCK_DOOR }, { "monitor_wall", MONITOR_WALL }, { "neon_panel", NEON_PANEL } }) {
            Block block = (Block) b[1];
            ACBlocks.registerExtra((String) b[0], block, new BlockItem(block, new Item.Settings()));
        }
        ACItems.registerExtra("baba_tracker", TRACKER);
        ACItems.registerExtra("dane_blueprint", BLUEPRINT);
        ACItems.registerExtra("great_dane", GREAT_DANE);
        ACItems.registerExtra("great_dane_spawn_egg", GREAT_DANE_SPAWN_EGG);
        ACItems.registerExtra("type_mantis_spawn_egg", MANTIS_SPAWN_EGG);
        ACItems.registerExtra("baba_yoshio_spawn_egg", BABA_SPAWN_EGG);
        FabricDefaultAttributeRegistry.register(ACEntities.GREAT_DANE, EntityGreatDane.createAttributes());
        FabricDefaultAttributeRegistry.register(ACEntities.MANTIS, EntityMantis.createAttributes());
        FabricDefaultAttributeRegistry.register(ACEntities.BABA, EntityBaba.createAttributes());
        Registry.register(Registries.STRUCTURE_TYPE, AcademyCraft.id("baba_hideout"), HIDEOUT_TYPE);
        Registry.register(Registries.STRUCTURE_PIECE, AcademyCraft.id("baba_hideout"), HIDEOUT_PIECE);
    }

    /** The natural spawning of the wild packs; the entity types must be registered first (ACEntities.register). */
    public static void registerSpawns() {
        SpawnRestriction.register(ACEntities.GREAT_DANE, SpawnLocationTypes.ON_GROUND,
                Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, EntityGreatDane::canSpawn);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), SpawnGroup.MONSTER, ACEntities.GREAT_DANE, 6, 2, 4);
    }

}
