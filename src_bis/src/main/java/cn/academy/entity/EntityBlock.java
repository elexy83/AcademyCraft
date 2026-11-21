package cn.academy.entity;

import cn.academy.AcademyCraft;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import cn.lambdalib2.util.entityx.event.CollideEvent;
import cn.lambdalib2.util.entityx.handlers.Rigidbody;
import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * An entity that renders block.
 * <p>
 * 1.21: the block id + metadata data parameters are a single block state, and ItemBlock#placeBlockAt is reproduced
 * by {@link #placeBlockAt(BlockPos)}.
 * @author WeAthFolD
 */
public class EntityBlock extends EntityAdvanced implements cn.lambdalib2.render.mc.IRenderPass {

    /**
     * Create an EntityBlock from the block given in the coordinate.
     * DOESN't set the coordinate, do it yourself!
     * @return An setup entity block, or null if convert failed.
     */
    public static EntityBlock convert(World world, BlockPos pos) {
        EntityBlock ret = new EntityBlock(world);
        if(!ret.setBlock(world.getBlockState(pos).getBlock(), world.getBlockState(pos)))
            return null;
        ret.setTileEntity(world.getBlockEntity(pos));
        return ret;
    }

    private static final TrackedData<BlockState> BLOCK_STATE = DataTracker.registerData(EntityBlock.class,
            TrackedDataHandlerRegistry.BLOCK_STATE);

    public Block block;
    public BlockState _blockState;
    public BlockEntity tileEntity;

    // other
    public boolean placeWhenCollide = true;

    PlayerEntity player;

    public float yaw, lastYaw, pitch, lastPitch;

    /** 1.12 readEntityFromNBT killed the entity: done on its first tick (see {@link #readCustomDataFromNbt}). */
    private boolean loadedFromNbt;

    /**
     * Server ctor. We use a player parameter to forge the ItemBlock#placeBlockAt function's parameter.
     */
    public EntityBlock(PlayerEntity _player) {
        this(_player.getWorld());
        player = _player;
    }

    public EntityBlock(World world) {
        this(ACEntities.ENTITY_BLOCK, world);
    }

    protected EntityBlock(EntityType<? extends EntityBlock> type, PlayerEntity _player) {
        this(type, _player.getWorld());
        player = _player;
    }

    public EntityBlock(EntityType<? extends EntityBlock> type, World world) {
        super(type, world);
        Rigidbody rb = new Rigidbody();
        rb.accurateCollision = true;
        this.addMotionHandler(rb);
        ignoreCameraFrustum = true;
    }

    // Additional hack for scala...
    public void constructServer(PlayerEntity _player) {
        player = _player;
    }

    // Hack...
    public void setPlaceFromServer(boolean value) {
        placeWhenCollide = value;

        NetworkMessage.sendToAllAround(
                TargetPoints.convert(this, 20),
                this, "spfs", value
        );
    }

    @NetworkMessage.Listener(channel="spfs", side={Side.CLIENT})
    private void hSpfs(boolean value) {
        placeWhenCollide = value;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(BLOCK_STATE, Blocks.AIR.getDefaultState());

        // setSize(1, 1): dimensions of the entity type
    }

    @Override
    public void tick() {
        if (loadedFromNbt) {
            discard();
            return;
        }

        super.tick();

        lastYaw = yaw;
        lastPitch = pitch;

        if(getWorld().isClient) {
            _blockState = dataTracker.get(BLOCK_STATE);
            block = _blockState.getBlock();
        } else {
            if(block != null) {
                dataTracker.set(BLOCK_STATE, _blockState);

                // FIXME
//                if(tileEntity != null)
//                    tileEntity.blockMetadata = -1;
            }
        }
    }

    @Override
    public void onFirstUpdate() {
        this.regEventHandler(new CollideEvent.CollideHandler() {

            /** Block#isReplaceable of 1.12: the material's flag, and only one snow layer for snow. */
            private boolean canReplace (BlockPos pos) {
                BlockState state = getWorld().getBlockState(pos);
                if (state.getBlock() instanceof SnowBlock)
                    return state.get(SnowBlock.LAYERS) == 1;
                return state.isReplaceable();
            }

            @Override
            public void onEvent(CollideEvent event) {
                if(placeWhenCollide && !getWorld().isClient && event.result.typeOfHit == RayTraceResult.Type.BLOCK) {
                    int tx = event.result.getBlockPos().getX();
                    int ty = event.result.getBlockPos().getY();
                    int tz = event.result.getBlockPos().getZ();

                    boolean isPlace = false;
                    BlockPos originPos = event.result.getBlockPos();
                    BlockPos placePos = originPos;
//                    Block hitblock = world.getBlockState(originPos).getBlock();
                    if(canReplace(originPos)) {
                        isPlace = true;
                        placePos = originPos;
                    } else if(canReplace(originPos.add(event.result.sideHit.getVector()))) {
                        isPlace = true;
                        placePos = originPos.add(event.result.sideHit.getVector());
                    } else {
                        for(int x = -1; x <= 1; x++) {
                            for(int y = -1; y <= 1; y++) {
                                for(int z = -1; z <= 1; z++) {
                                    if (x != 0 && y != 0 && z != 0) {
                                        if (!isPlace) {
                                            if(canReplace(originPos.add(x, y, z))) {
                                                isPlace = true;
                                                placePos = originPos.add(x, y, z);
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isPlace) {
                        placeBlockAt(placePos);
                    } else {
                        int iter = 10;
                        while (iter --> 0) {
//                            Block hitblock = world.getBlockState(new BlockPos(tx, ty, tz)).getBlock();
                            if(!canReplace(new BlockPos(tx, ty, tz))) {
//                            ForgeDirection dir = ForgeDirection.values()[event.result.sideHit];
                                tx += event.result.sideHit.getVector().getX();
                                ty += event.result.sideHit.getVector().getY();
                                tz += event.result.sideHit.getVector().getZ();
                            } else {
                                placeBlockAt(new BlockPos(tx, ty, tz));
                                isPlace = true;
                                break;
                            }
                        }
                    }
                    if (!isPlace) {
                        AcademyCraft.log.error("EntityBlock Lost: " + event.result.toString());
                    }
                    discard();
                }
            }

        });

        if(!getWorld().isClient && tileEntity != null) {
            try {
                NbtCompound tag = tileEntity.createNbtWithIdentifyingData(getWorld().getRegistryManager());

                NetworkMessage.sendToDimension(getWorld().getRegistryKey().getValue(), this, "sync_te",
                        tileEntity.getClass().getName(), tag);
            } catch(Exception e) {
                AcademyCraft.log.error("Error syncing te", e);
            }
        }
    }

    /**
     * ItemBlock#placeBlockAt of 1.12, called with {@code new ItemStack(block, 0, metadata)}: a stack of size 0, which
     * is empty (so no BlockEntityTag is applied and the placement callbacks get an empty stack).
     */
    private void placeBlockAt(BlockPos pos) {
        World world = getWorld();
        if (!world.setBlockState(pos, _blockState, 11))
            return;

        BlockState state = world.getBlockState(pos);
        if (state.getBlock() == block) {
            block.onPlaced(world, pos, state, player, ItemStack.EMPTY);
            if (player instanceof ServerPlayerEntity)
                Criteria.PLACED_BLOCK.trigger((ServerPlayerEntity) player, pos, ItemStack.EMPTY);
        }
    }

    public boolean isAvailable() {
        return block != null;
    }

    public void setBlock(Block _block) {
        block = _block;
        _blockState = block.getDefaultState();
    }

    public boolean setBlock(Block _block, BlockState blockState) {
        if(_block.asItem() == Items.AIR)
            return false;
        block = _block;
        _blockState = blockState;
        return true;
    }

    public void setTileEntity(BlockEntity _te) {
        tileEntity = _te;
    }

    public boolean shouldRender() {
        return block != null;
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        // TileEntity#shouldRenderInPass of 1.12 defaulted to pass 0
        return (block != null /* FIXME && block.getRenderBlockPass() == pass */ ) ||
                (tileEntity != null && (tileEntity instanceof cn.lambdalib2.render.mc.IRenderPass ?
                    ((cn.lambdalib2.render.mc.IRenderPass) tileEntity).shouldRenderInPass(pass) : pass == 0));
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        // setDead() of 1.12, delayed to the first tick: 1.21 doesn't expect an entity to be removed while it's loaded
        loadedFromNbt = true;
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {

    }

    @NetworkMessage.Listener(channel="sync_te", side=Side.CLIENT)
    private void hSyncTE(String className, NbtCompound initTag) {
        try {
            // 1.21 block entities are built from their type (the id in the tag) at a position, for a block state
            BlockEntity te = BlockEntity.createFromNbt(BlockEntity.posFromNbt(initTag), dataTracker.get(BLOCK_STATE),
                    initTag, getWorld().getRegistryManager());
            if (te == null)
                throw new IllegalStateException("Unknown block entity");
            te.setWorld(getWorld());
            tileEntity = te;
        } catch(Exception e) {
            AcademyCraft.log.error("Unable to sync tileEntity " + className, e);
        }
    }

}
