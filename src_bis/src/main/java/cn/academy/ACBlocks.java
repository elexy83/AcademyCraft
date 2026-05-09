package cn.academy;

import cn.academy.ability.develop.DeveloperType;
import cn.academy.block.block.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

/**
 * Block and BlockItem registry for AcademyCraft - Fabric 1.21.1 port.
 *
 * Port notes:
 * - @RegistryCallback replaced with direct Registry.register calls.
 * - setCreativeTab(AcademyCraft.cct) handled via ItemGroupEvents.
 * - ModelLoader.setCustomModelResourceLocation no longer needed; models
 *   registered via standard assets/academy/models/item/*.json files.
 * - ItemBlockMulti (LambdaLib2 multiblock) replaced with standard BlockItem
 *   for now; TODO: re-implement multiblock logic.
 */
public class ACBlocks {

    // ---- Ores ----
    public static final BlockGenericOre CRYSTAL_ORE        = new BlockGenericOre(3.0f, 2);
    public static final BlockGenericOre IMAGSIL_ORE        = new BlockGenericOre(3.75f, 2);
    public static final BlockGenericOre RESO_ORE           = new BlockGenericOre(3.0f, 2);
    public static final BlockGenericOre CONSTRAINT_METAL   = new BlockGenericOre(4.0f, 1);

    // ---- Machines ----
    public static final BlockNode       NODE_BASIC         = new BlockNode(BlockNode.NodeType.BASIC);
    public static final BlockNode       NODE_STANDARD      = new BlockNode(BlockNode.NodeType.STANDARD);
    public static final BlockNode       NODE_ADVANCED      = new BlockNode(BlockNode.NodeType.ADVANCED);
    public static final BlockMatrix     MATRIX             = new BlockMatrix();
    public static final BlockPhaseGen   PHASE_GEN          = new BlockPhaseGen();
    public static final BlockSolarGen   SOLAR_GEN          = new BlockSolarGen();
    public static final BlockWindGenBase WINDGEN_BASE      = new BlockWindGenBase();
    public static final BlockWindGenMain WINDGEN_MAIN      = new BlockWindGenMain();
    public static final BlockWindGenPillar WINDGEN_PILLAR  = new BlockWindGenPillar();
    public static final BlockMetalFormer METAL_FORMER      = new BlockMetalFormer();
    public static final BlockImagFusor  IMAG_FUSOR         = new BlockImagFusor();

    // ---- Utility / Special ----
    public static final Block           MACHINE_FRAME      = new Block(Block.Settings.create().strength(2.5f).requiresTool());
    public static final BlockDeveloper  DEV_NORMAL         = new BlockDeveloper(DeveloperType.NORMAL);
    public static final BlockDeveloper  DEV_ADVANCED       = new BlockDeveloper(DeveloperType.ADVANCED);
    public static final BlockCatEngine  CAT_ENGINE         = new BlockCatEngine();
    public static final BlockAbilityInterferer ABILITY_INTERFERER = new BlockAbilityInterferer();
    public static final BlockImagPhase  IMAG_PHASE         = new BlockImagPhase();

    private ACBlocks() {}

    public static void register() {
        // Ores
        reg("crystal_ore",       CRYSTAL_ORE,       true);
        reg("imagsil_ore",       IMAGSIL_ORE,       true);
        reg("reso_ore",          RESO_ORE,           true);
        reg("constraint_metal",  CONSTRAINT_METAL,  true);

        // Nodes
        reg("node_basic",        NODE_BASIC,        true);
        reg("node_standard",     NODE_STANDARD,     true);
        reg("node_advanced",     NODE_ADVANCED,     true);

        // Machines
        reg("matrix",            MATRIX,            true);
        reg("phase_gen",         PHASE_GEN,         true);
        reg("solar_gen",         SOLAR_GEN,         true);
        reg("windgen_base",      WINDGEN_BASE,      true);
        reg("windgen_main",      WINDGEN_MAIN,      true);
        reg("windgen_pillar",    WINDGEN_PILLAR,    true);
        reg("metal_former",      METAL_FORMER,      true);
        reg("imag_fusor",        IMAG_FUSOR,        true);

        // Special
        reg("machine_frame",     MACHINE_FRAME,     true);
        reg("dev_normal",        DEV_NORMAL,        true);
        reg("dev_advanced",      DEV_ADVANCED,      true);
        reg("cat_engine",        CAT_ENGINE,        true);
        reg("ability_interferer",ABILITY_INTERFERER,true);
        reg("imag_phase",        IMAG_PHASE,        true);

        // Add all blocks to the AcademyCraft creative tab
        ItemGroupEvents.modifyEntriesEvent(AcademyCraft.CREATIVE_TAB_KEY).register(entries -> {
            entries.add(CRYSTAL_ORE);
            entries.add(IMAGSIL_ORE);
            entries.add(RESO_ORE);
            entries.add(CONSTRAINT_METAL);
            entries.add(NODE_BASIC);
            entries.add(NODE_STANDARD);
            entries.add(NODE_ADVANCED);
            entries.add(MATRIX);
            entries.add(PHASE_GEN);
            entries.add(SOLAR_GEN);
            entries.add(WINDGEN_BASE);
            entries.add(WINDGEN_MAIN);
            entries.add(WINDGEN_PILLAR);
            entries.add(METAL_FORMER);
            entries.add(IMAG_FUSOR);
            entries.add(MACHINE_FRAME);
            entries.add(DEV_NORMAL);
            entries.add(DEV_ADVANCED);
            entries.add(CAT_ENGINE);
            entries.add(ABILITY_INTERFERER);
            entries.add(IMAG_PHASE);
        });
    }

    private static void reg(String name, Block block, boolean withBlockItem) {
        Identifier id = AcademyCraft.id(name);
        Registry.register(Registries.BLOCK, id, block);
        if (withBlockItem) {
            Registry.register(Registries.ITEM, id,
                    new BlockItem(block, new Item.Settings()));
        }
    }
}
