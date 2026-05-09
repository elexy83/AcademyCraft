package cn.academy.block.block;

import cn.academy.block.tileentity.TileNode;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

/**
 * Wireless Energy Node block (3 variants: BASIC, STANDARD, ADVANCED).
 *
 * Port notes:
 * - PropertyBool/PropertyInteger → BooleanProperty/IntProperty (same concept, different import).
 * - IBlockState.withProperty() → BlockState.with().
 * - getBlockMetadata() removed; NodeType is determined by which block instance is used
 *   (3 separate instances registered under node_basic, node_standard, node_advanced).
 * - GuiHandlerBase → NamedScreenHandlerFactory on TileNode.
 * - ITickable → BlockEntityTicker returned from getTicker().
 */
public class BlockNode extends ACBlockContainer {

    public static final BooleanProperty CONNECTED = BooleanProperty.of("connected");
    public static final IntProperty ENERGY = IntProperty.of("energy", 0, 4);

    public enum NodeType {
        BASIC   ("basic",    15000, 150,  9,  5),
        STANDARD("standard", 50000, 300, 12, 10),
        ADVANCED("advanced",200000, 900, 19, 20);

        public final int maxEnergy, bandwidth, range, capacity;
        public final String name;

        NodeType(String name, int maxEnergy, int bandwidth, int range, int capacity) {
            this.name = name;
            this.maxEnergy = maxEnergy;
            this.bandwidth = bandwidth;
            this.range = range;
            this.capacity = capacity;
        }
    }

    public final NodeType nodeType;

    public BlockNode(NodeType type) {
        super(Block.Settings.create().strength(2.5f).requiresTool());
        this.nodeType = type;
        setDefaultState(getStateManager().getDefaultState()
                .with(CONNECTED, false)
                .with(ENERGY, 0));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(CONNECTED, ENERGY);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state,
                         @Nullable LivingEntity placer, ItemStack itemStack) {
        if (placer instanceof PlayerEntity player) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof TileNode node) {
                node.setPlacerName(player.getName().getString());
            }
        }
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileNode(nodeType, pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient) return null;
        return (w, pos, s, be) -> {
            if (be instanceof TileNode node) node.tick(w, pos, s);
        };
    }
}
