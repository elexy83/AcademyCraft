package cn.academy.block.block;

import cn.academy.ability.develop.DeveloperType;
import cn.academy.block.tileentity.TileDeveloper;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: the block highlight (DrawBlockHighlightEvent canceled for developers) is canceled by the client
 * (WorldRenderEvents.BEFORE_BLOCK_OUTLINE, see AcademyCraftClient).
 */
public class BlockDeveloper extends ACBlockMulti {

    public final DeveloperType type;

    public BlockDeveloper(DeveloperType _type) {
        // Material.ROCK, setHardness(4.0f), setHarvestLevel("pickaxe", 2) (block tags)
        super(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresTool().strength(4.0f));
        type = _type;

        this.addSubBlock(0, 1, 0);
        this.addSubBlock(0, 0, 1);
        this.addSubBlock(0, 1, 1);
        this.addSubBlock(0, 2, 1);
        this.addSubBlock(0, 0, 2);
        this.addSubBlock(0, 1, 2);
        this.addSubBlock(0, 2, 2);

        finishInit();
    }

    /** onBlockActivated of 1.12. */
    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        BlockEntity te = world.getBlockEntity(pos);
        if(te instanceof TileDeveloper && !player.isSneaking()) {
            if(!world.isClient) {
                TileDeveloper td = (TileDeveloper) te;
                if(td.getUser() == null) {
                    td.use(player);
                }
            }
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return type == DeveloperType.NORMAL ? new TileDeveloper.Normal(pos, state) : new TileDeveloper.Advanced(pos, state);
    }

    @Override
    public double[] getRotCenter() {
        return new double[] { 0.5, 0, 0.5 };
    }

}
