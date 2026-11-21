package cn.academy.block;

import cn.academy.ACBlocks;
import cn.academy.AcademyCraft;
import cn.academy.block.tileentity.*;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Block entity types (the original registered its @RegTileEntity classes as "academy:&lt;SimpleClassName&gt;", which
 * 1.12's ResourceLocation lowercased). 1.21 needs a type per tile class, bound to the blocks that create it.
 */
public final class ACTileEntities {

    private ACTileEntities() {}

    public static final BlockEntityType<TileAbilityInterferer> ABILITY_INTERFERER =
            type(TileAbilityInterferer::new, ACBlocks.ability_interferer);
    public static final BlockEntityType<TileCatEngine> CAT_ENGINE = type(TileCatEngine::new, ACBlocks.cat_engine);
    public static final BlockEntityType<TileDeveloper.Normal> DEVELOPER_NORMAL =
            type(TileDeveloper.Normal::new, ACBlocks.dev_normal);
    public static final BlockEntityType<TileDeveloper.Advanced> DEVELOPER_ADVANCED =
            type(TileDeveloper.Advanced::new, ACBlocks.dev_advanced);
    public static final BlockEntityType<TileImagFusor> IMAG_FUSOR = type(TileImagFusor::new, ACBlocks.imag_fusor);
    public static final BlockEntityType<TileImagPhase> IMAG_PHASE = type(TileImagPhase::new, ACBlocks.imag_phase);
    public static final BlockEntityType<TileMatrix> MATRIX = type(TileMatrix::new, ACBlocks.matrix);
    public static final BlockEntityType<TileMetalFormer> METAL_FORMER = type(TileMetalFormer::new, ACBlocks.metal_former);
    public static final BlockEntityType<TileNode> NODE =
            type(TileNode::new, ACBlocks.node_basic, ACBlocks.node_standard, ACBlocks.node_advanced);
    public static final BlockEntityType<TilePhaseGen> PHASE_GEN = type(TilePhaseGen::new, ACBlocks.phase_gen);
    public static final BlockEntityType<TileSolarGen> SOLAR_GEN = type(TileSolarGen::new, ACBlocks.solar_gen);
    public static final BlockEntityType<TileWindGenBase> WINDGEN_BASE = type(TileWindGenBase::new, ACBlocks.windgen_base);
    public static final BlockEntityType<TileWindGenMain> WINDGEN_MAIN = type(TileWindGenMain::new, ACBlocks.windgen_main);
    public static final BlockEntityType<TileWindGenPillar> WINDGEN_PILLAR =
            type(TileWindGenPillar::new, ACBlocks.windgen_pillar);

    private static <T extends BlockEntity> BlockEntityType<T> type(BlockEntityType.BlockEntityFactory<? extends T> factory,
                                                                 Block... blocks) {
        return BlockEntityType.Builder.<T>create(factory, blocks).build(null);
    }

    private static void reg(String simpleName, BlockEntityType<?> type) {
        Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id(simpleName.toLowerCase(java.util.Locale.ROOT)), type);
    }

    /** RegTileEntityImpl of the original. Called after the blocks are registered. */
    public static void register() {
        reg("TileAbilityInterferer", ABILITY_INTERFERER);
        reg("TileCatEngine", CAT_ENGINE);
        reg("Normal", DEVELOPER_NORMAL);       // TileDeveloper.Normal
        reg("Advanced", DEVELOPER_ADVANCED);   // TileDeveloper.Advanced
        reg("TileImagFusor", IMAG_FUSOR);
        reg("TileImagPhase", IMAG_PHASE);
        reg("TileMatrix", MATRIX);
        reg("TileMetalFormer", METAL_FORMER);
        reg("TileNode", NODE);
        reg("TilePhaseGen", PHASE_GEN);
        reg("TileSolarGen", SOLAR_GEN);
        reg("TileWindGenBase", WINDGEN_BASE);
        reg("TileWindGenMain", WINDGEN_MAIN);
        reg("TileWindGenPillar", WINDGEN_PILLAR);
    }
}
