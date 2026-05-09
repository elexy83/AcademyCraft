package cn.academy.block.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.intprovider.UniformIntProvider;
import net.minecraft.util.math.random.Random;

import java.util.List;

/**
 * Generic ore block with configurable drops and harvest level.
 *
 * Port notes:
 * - BlockOre (1.12.2) → ExperienceDroppingBlock (1.21.1) for XP on mining.
 * - setDropData() now stored; actual drop override via getDroppedStacks won't compile
 *   without access to the world/pos context—use loot tables in production.
 *   For now: a TODO flag marks where loot table JSON must be created.
 * - setHarvestLevel() → moved to Block.Settings.requiresTool() + tag in
 *   data/minecraft/tags/blocks/needs_stone_tool.json etc.
 *
 * TODO (per-ore): create loot tables at
 *   assets/academy/loot_tables/blocks/<name>.json
 */
public class BlockGenericOre extends ExperienceDroppingBlock {

    private Item dropItem = null;
    private int dropMin = 1;
    private int dropMax = 1;

    public BlockGenericOre(float hardness, int harvestLevel) {
        super(UniformIntProvider.create(0, 2),
                Block.Settings.create()
                        .strength(hardness, hardness * 3)
                        .requiresTool());
    }

    public BlockGenericOre setDropData(Item item, int from, int to) {
        this.dropItem = item;
        this.dropMin = from;
        this.dropMax = to;
        return this;
    }

    public Item getDropItem() { return dropItem; }
    public int getDropMin()   { return dropMin; }
    public int getDropMax()   { return dropMax; }
}
