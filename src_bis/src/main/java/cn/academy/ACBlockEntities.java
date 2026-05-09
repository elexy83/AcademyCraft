package cn.academy;

import cn.academy.block.block.BlockNode;
import cn.academy.block.tileentity.*;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Registers all BlockEntityType instances for AcademyCraft.
 *
 * Port notes:
 * - @RegTileEntity (LambdaLib2) → manual BlockEntityType.Builder.create(...).build() calls.
 * - Each BlockEntityType references the Block(s) it is valid for.
 * - Ticking is handled via Block.getTicker(), NOT here.
 */
public final class ACBlockEntities {

    public static BlockEntityType<TileNode>              NODE;
    public static BlockEntityType<TileMatrix>            MATRIX;
    public static BlockEntityType<TilePhaseGen>          PHASE_GEN;
    public static BlockEntityType<TileSolarGen>          SOLAR_GEN;
    public static BlockEntityType<TileWindGen>           WINDGEN_MAIN;
    public static BlockEntityType<TileMetalFormer>       METAL_FORMER;
    public static BlockEntityType<TileImagFusor>         IMAG_FUSOR;
    public static BlockEntityType<TileDeveloper>         DEVELOPER;
    public static BlockEntityType<TileCatEngine>         CAT_ENGINE;
    public static BlockEntityType<TileAbilityInterferer> ABILITY_INTERFERER;

    private ACBlockEntities() {}

    public static void register() {
        NODE = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("node"),
                BlockEntityType.Builder.create(
                        // NodeType is passed via block instance; we need 3 separate constructors.
                        // Workaround: use BASIC as default; type is overridden by BlockNode.createBlockEntity.
                        (pos, state) -> new TileNode(
                                state.getBlock() instanceof BlockNode bn ? bn.nodeType : BlockNode.NodeType.BASIC,
                                pos, state),
                        ACBlocks.NODE_BASIC, ACBlocks.NODE_STANDARD, ACBlocks.NODE_ADVANCED
                ).build(null));

        MATRIX = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("matrix"),
                BlockEntityType.Builder.create(TileMatrix::new, ACBlocks.MATRIX).build(null));

        PHASE_GEN = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("phase_gen"),
                BlockEntityType.Builder.create(TilePhaseGen::new, ACBlocks.PHASE_GEN).build(null));

        SOLAR_GEN = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("solar_gen"),
                BlockEntityType.Builder.create(TileSolarGen::new, ACBlocks.SOLAR_GEN).build(null));

        WINDGEN_MAIN = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("windgen_main"),
                BlockEntityType.Builder.create(TileWindGen::new, ACBlocks.WINDGEN_MAIN).build(null));

        METAL_FORMER = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("metal_former"),
                BlockEntityType.Builder.create(TileMetalFormer::new, ACBlocks.METAL_FORMER).build(null));

        IMAG_FUSOR = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("imag_fusor"),
                BlockEntityType.Builder.create(TileImagFusor::new, ACBlocks.IMAG_FUSOR).build(null));

        DEVELOPER = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("developer"),
                BlockEntityType.Builder.create(
                        (pos, state) -> new TileDeveloper(
                                state.getBlock() instanceof cn.academy.block.block.BlockDeveloper bd
                                        ? bd.developerType
                                        : cn.academy.ability.develop.DeveloperType.NORMAL,
                                pos, state),
                        ACBlocks.DEV_NORMAL, ACBlocks.DEV_ADVANCED
                ).build(null));

        CAT_ENGINE = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("cat_engine"),
                BlockEntityType.Builder.create(TileCatEngine::new, ACBlocks.CAT_ENGINE).build(null));

        ABILITY_INTERFERER = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("ability_interferer"),
                BlockEntityType.Builder.create(TileAbilityInterferer::new, ACBlocks.ABILITY_INTERFERER).build(null));
    }
}
