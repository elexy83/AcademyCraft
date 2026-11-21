package cn.academy.block.block;

import cn.academy.block.container.ContainerNode;
import cn.academy.block.tileentity.TileNode;
import cn.academy.energy.client.ui.GuiNode;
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
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Wireless Node block.
 * @author WeathFolD
 * <p>
 * 1.21: CONNECTED and ENERGY were the "actual state" of 1.12, computed from the tile entity when rendering. They are
 * stored in the state here, and the client sets them from the values it receives (see TileNode#hSync).
 */
public class BlockNode extends ACBlockContainer {

    public static BooleanProperty CONNECTED = BooleanProperty.of("connected");
    public static IntProperty ENERGY = IntProperty.of("energy", 0, 4);

    public enum NodeType implements StringIdentifiable {
        BASIC("basic", 15000, 150, 9, 5),
        STANDARD("standard", 50000, 300, 12, 10),
        ADVANCED("advanced", 200000, 900, 19, 20);

        public final int maxEnergy, bandwidth, range, capacity;
        public final String name;

        NodeType(String _name, int _maxEnergy, int _bandwidth, int _range, int _capacity) {
            name = _name;
            maxEnergy = _maxEnergy;
            bandwidth = _bandwidth;
            range = _range;
            capacity = _capacity;
        }

        public String getName() {
            return name;
        }

        @Override
        public String asString() {
            return name;
        }
    }

    public final NodeType type;

    /** getActualState of 1.12. */
    public static BlockState getActualState(BlockState state, BlockEntity te) {
        boolean enabled;
        int pct;
        if(te instanceof TileNode) {
            TileNode node = (TileNode) te;
            enabled = node.enabled;
            pct = (int) Math.min(4, Math.round((4 * node.getEnergy() / node.getMaxEnergy())));
        } else {
            enabled = false;
            pct = 0;
        }
        return state
            .with(CONNECTED, enabled)
            .with(ENERGY, pct);
    }

    public BlockNode(NodeType _type) {
        // Material.ROCK, setHardness(2.5f), setHarvestLevel("pickaxe", 1) (block tags)
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(2.5f), guiHandler);
        type = _type;
        setDefaultState(getStateManager().getDefaultState().with(CONNECTED, false).with(ENERGY, 0));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(CONNECTED, ENERGY);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (placer instanceof PlayerEntity) {
            BlockEntity tile = world.getBlockEntity(pos);
            if (tile instanceof TileNode) {
                ((TileNode) tile).setPlacer((PlayerEntity) placer);
            }
        }
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TileNode(pos, state);
    }

    @RegGuiHandler
    public static GuiHandlerBase guiHandler = new GuiHandlerBase() {
        @Override
        protected Object getClientContainer(PlayerEntity player, World world, int x, int y, int z) {
            ContainerNode c = (ContainerNode) getServerContainer(player, world, x, y, z);
            return c == null ? null : GuiNode.apply(c);
        }

        @Override
        protected Object getServerContainer(PlayerEntity player, World world, int x, int y, int z) {
            TileNode te = check(world, x, y, z);
            return te == null ? null : new ContainerNode(te, player);
        }

        private TileNode check(World world, int x, int y, int z) {
            BlockEntity te = world.getBlockEntity(new BlockPos(x, y, z));
            return (TileNode) (te instanceof TileNode ? te : null);
        }
    };

}
