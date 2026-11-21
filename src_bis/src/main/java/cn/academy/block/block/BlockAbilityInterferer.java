package cn.academy.block.block;

import cn.academy.block.TileAbilityInterferer;
import cn.academy.block.container.ContainAbilityInterferer;
import cn.academy.crafting.client.ui.GuiAbilityInterferer;
import cn.lambdalib2.registry.mc.gui.GuiHandlerBase;
import cn.lambdalib2.registry.mc.gui.RegGuiHandler;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Created by Paindar on 2017/3/31.
 * <p>
 * 1.21: PROP_ON was the "actual state" of 1.12 (from the tile entity, evaluated when the block was re-rendered after the
 * tile entity's sync): the client sets it after a sync (TileAbilityInterferer#onSync).
 */
public class BlockAbilityInterferer extends ACBlockContainer
{

    public static final BooleanProperty PROP_ON = BooleanProperty.of("on");

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int  x, int y, int z){
            ContainAbilityInterferer container = (ContainAbilityInterferer)getServerContainer(player, world, x, y, z);
            if (container == null)
                return null;
            return GuiAbilityInterferer.apply(container);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player,World world,int x,int y,int z){
            BlockEntity tile = world.getBlockEntity(new BlockPos(x, y, z));
            if(tile instanceof TileAbilityInterferer)
                return new ContainAbilityInterferer((TileAbilityInterferer)tile, player);
            return null;
        }
    };

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(PROP_ON);
    }

    /** getActualState of 1.12 */
    public static BlockState getActualState(BlockState state, BlockEntity tile) {
        boolean on = false;
        if (tile instanceof TileAbilityInterferer)
        {
            if (((TileAbilityInterferer) tile).enabled())
                on = true;
        }
        return state.with(PROP_ON, on);
    }

    public BlockAbilityInterferer() {
        // Material.ROCK (no hardness set: 0)
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().breakInstantly(), guiHandler);
        setDefaultState(getStateManager().getDefaultState().with(PROP_ON, false));
    }


    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state)
    {
        return new TileAbilityInterferer(pos, state);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockEntity tile = world.getBlockEntity(pos);
        if(placer instanceof PlayerEntity && tile instanceof  TileAbilityInterferer) {
            ((TileAbilityInterferer)tile).setPlacer((PlayerEntity)placer);
        }
    }

}
