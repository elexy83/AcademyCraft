package cn.academy.ability.vanilla.darkmatter.machine;

import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.darkmatter.DarkMatterData;
import cn.academy.ability.vanilla.darkmatter.DarkMatterHelper;
import cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle;
import cn.academy.ability.vanilla.darkmatter.machine.client.GuiMatterFabricator;
import cn.academy.block.block.ACBlockMulti;
import cn.academy.datapart.AbilityData;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The matter fabricator (not part of the original mod): 3x3x3 blocks, centered on the block it is placed on.
 * Right click: its screen. Sneaking with an empty hand, a Dark Matter player of level 5 creates his white beetle when
 * it is full and his beetle is dead: no creation time, but he falls to half a heart.
 */
public class BlockMatterFabricator extends ACBlockMulti {

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerMatterFabricator container = (ContainerMatterFabricator) getServerContainer(player, world, x, y, z);
            return container == null ? null : GuiMatterFabricator.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            BlockEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            return te instanceof TileMatterFabricator tile ? new ContainerMatterFabricator(player, tile) : null;
        }
    };

    public BlockMatterFabricator() {
        super(AbstractBlock.Settings.create().mapColor(MapColor.WHITE).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(4.0f, 12.0f).nonOpaque().allowsSpawning((s, w, p, t) -> false));
        for (int x = -1; x <= 1; ++x) {
            for (int y = 0; y < 3; ++y) {
                for (int z = -1; z <= 1; ++z) {
                    if (x != 0 || y != 0 || z != 0) {
                        addSubBlock(x, y, z);
                    }
                }
            }
        }
        finishInit();
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileMatterFabricator(pos, state);
    }

    /** The machine is centered on its origin block. */
    @Override
    public double[] getRotCenter() {
        return new double[] { 0.5, 0, 0.5 };
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        BlockPos origin = getOrigin(world, pos);
        if (origin == null) {
            return ActionResult.PASS;
        }
        if (!player.isSneaking()) {
            guiHandler.openGuiContainer(player, world, origin.getX(), origin.getY(), origin.getZ());
        } else if (!world.isClient && player instanceof ServerPlayerEntity sp &&
                world.getBlockEntity(origin) instanceof TileMatterFabricator tile) {
            create(sp, tile);
        }
        return ActionResult.SUCCESS;
    }

    /** Whether the player may use the fabricator: Dark Matter, level 5. */
    public static boolean canUse(PlayerEntity player) {
        AbilityData aData = AbilityData.get(player);
        return aData.getCategoryNullable() == VanillaCategories.darkMatter && aData.getLevel() >= 5;
    }

    private static void create(ServerPlayerEntity player, TileMatterFabricator tile) {
        if (!canUse(player)) {
            DarkMatterHelper.fail(player, "fabricator.need_level");
            return;
        }
        if (!tile.isCharged()) {
            DarkMatterHelper.fail(player, "fabricator.not_charged", (int) tile.getEnergy(),
                    (int) TileMatterFabricator.CAPACITY);
            return;
        }
        DarkMatterData data = DarkMatterData.get(player);
        if (data.beetle() != null && findBeetle(player.getServer(), data.beetle()) != null) {
            DarkMatterHelper.fail(player, "fabricator.alive");
            return;
        }
        ServerWorld world = (ServerWorld) tile.getWorld();
        EntityWhiteBeetle beetle = ACEntities.WHITE_BEETLE.create(world);
        if (beetle == null) {
            return;
        }
        BlockPos o = tile.getPos();
        beetle.refreshPositionAndAngles(o.getX() + 0.5, o.getY() + 3.2, o.getZ() + 0.5, player.getYaw(), 0);
        beetle.setCreator(player);
        world.spawnEntity(beetle);
        data.setBeetle(beetle.getUuid());
        tile.drain();
        player.setHealth(1.0f); // half a heart: the price of the creation
        Vec3d at = beetle.getPos().add(0, 0.5, 0);
        DMEffects.converge(beetle, at);
        DarkMatterHelper.play(beetle, at, DMSounds.CREATE, 1.2f, 0.9f);
        DarkMatterHelper.play(beetle, at, DMSounds.PRISM_ON, 1.0f, 1.2f);
        DarkMatterHelper.info(player, "fabricator.created");
    }

    /** The living white beetle with that id, in any world. */
    @Nullable
    public static Entity findBeetle(@Nullable MinecraftServer server, UUID id) {
        if (server == null) {
            return null;
        }
        for (ServerWorld world : server.getWorlds()) {
            if (world.getEntity(id) instanceof EntityWhiteBeetle beetle && beetle.isAlive()) {
                return beetle;
            }
        }
        return null;
    }

}
