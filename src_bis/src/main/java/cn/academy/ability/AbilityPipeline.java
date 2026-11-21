package cn.academy.ability;

import cn.academy.AcademyCraft;
import cn.academy.event.BlockDestroyEvent;
import net.minecraft.util.math.BlockPos;
import cn.lambdalib2.event.SubscribeEvent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.config.Configuration;
import cn.lambdalib2.config.Property;
import org.apache.commons.lang3.ArrayUtils;

/**
 * INTERNAL CLASS
 */
public class AbilityPipeline {

    private AbilityPipeline() {}

    /**
     * @return Whether we can break any block at all
     */
    static boolean canBreakBlock(World world) {
        return propDestroyBlocks.getBoolean() || isWorldWhitelisted(world);
    }

    /**
     * 1.12 matched the world id or its save folder name. Worlds have no int id anymore: the world identifier
     * (e.g. minecraft:the_nether) and the legacy vanilla ids / folders (0, -1, 1, DIM-1, DIM1) are accepted.
     */
    private static boolean isWorldWhitelisted(World world) {
        String[] list = propWorldsDestroyingBlocks.getStringList();
        String id = world.getRegistryKey().getValue().toString();
        String legacyId = null, saveFolder = null;
        if (world.getRegistryKey() == World.OVERWORLD) {
            legacyId = "0";
        } else if (world.getRegistryKey() == World.NETHER) {
            legacyId = "-1";
            saveFolder = "DIM-1";
        } else if (world.getRegistryKey() == World.END) {
            legacyId = "1";
            saveFolder = "DIM1";
        }
        return ArrayUtils.contains(list, id) ||
                (legacyId != null && ArrayUtils.contains(list, legacyId)) ||
                (saveFolder != null && ArrayUtils.contains(list, saveFolder));
    }

    static boolean isAllWorldDisableBreakBlock() {
        return !propDestroyBlocks.getBoolean() && propWorldsDestroyingBlocks.getIntList().length == 0;
    }

    /**
     * @return Whether PvP is enabled.
     */
    static boolean canAttackPlayer() {
        return propAttackPlayer.getBoolean();
    }

    /**
     * Tests if the block at the specified coordinates can be broken by a
     * certain player.
     * @return Whether the block can be really broken.
     */
    static boolean canBreakBlock(World world, PlayerEntity player,
        int x, int y, int z)
    {
        return !MinecraftForge.EVENT_BUS.post(
            new BlockDestroyEvent(world, player, new BlockPos(x, y, z)));
    }
    static boolean canBreakBlock(World world, PlayerEntity player, BlockPos pos)
    {
        return !MinecraftForge.EVENT_BUS.post(
                new BlockDestroyEvent(world, player, pos));
    }

    public static boolean canUseMouseWheel(){
        return propUseMouseWheel.getBoolean();
    }

    /**
     * Tests if the block at the specified coordinates can be broken.
     * @return Whether the block can be really broken.
     */
    static boolean canBreakBlock(World world, int x, int y, int z) {
        return !MinecraftForge.EVENT_BUS.post(
            new BlockDestroyEvent(world, new BlockPos(x, y, z)));
    }
    static boolean canBreakBlock(World world, BlockPos pos) {
        return !MinecraftForge.EVENT_BUS.post(
                new BlockDestroyEvent(world, pos));
    }

    /**
     * Tests if the block at the specified coordinates can be broken by a
     * certain player.
     * @return Whether the block can be really broken.
     */
    static boolean canBreakBlock(PlayerEntity player, int x, int y, int z) {
        return !MinecraftForge.EVENT_BUS.post(
            new BlockDestroyEvent(player, new BlockPos(x, y, z)));
    }
    static boolean canBreakBlock(PlayerEntity player, BlockPos pos) {
        return !MinecraftForge.EVENT_BUS.post(
                new BlockDestroyEvent(player, pos));
    }

    // PROPERTIES
    private static Property propAttackPlayer;
    private static Property propDestroyBlocks;
    private static Property propWorldsDestroyingBlocks;
    private static Property propUseMouseWheel;

    /* @StateEventCallback */
    public static void _init() {
        Configuration conf = AcademyCraft.config;

        propAttackPlayer = conf.get("generic", "attackPlayer", true, "Whether the skills are effective on players.");
        propDestroyBlocks = conf.get("generic", "destroyBlocks", true, "Whether the skills will destroy blocks in the world.");
        propWorldsDestroyingBlocks = conf.get("generic", "worldsWhitelistedDestroyingBlocks", new String[]{},
                "The worlds which whitelisted destroying blocks. World IDs, sub folder names and world names are all supported.");
        propUseMouseWheel = conf.get("generic","useMouseWheel",false,"Whether teleporter can use mouse wheel to control the destination.");
        MinecraftForge.EVENT_BUS.register(new AbilityPipeline());
    }

    @SubscribeEvent
    public void onBlockDestroy(BlockDestroyEvent event) {
        if(!canBreakBlock(event.world))
            event.setCanceled(true);
    }

}