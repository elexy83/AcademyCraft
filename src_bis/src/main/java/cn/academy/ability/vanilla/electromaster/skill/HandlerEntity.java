package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.vanilla.electromaster.CatElectromaster;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.util.IBlockSelector;
import cn.lambdalib2.util.WorldUtils;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * The mine detect view (client only). 1.21 needs an entity type: {@link ACEntities#MINE_DETECT_HANDLER}.
 */
public class HandlerEntity extends EntityAdvanced implements IRenderPass {

    public final IBlockSelector blockFilter = (world, x, y, z, block) -> CatElectromaster.isOreBlock(block);

    public final List<MineElem> aliveSims = new ArrayList<>();

    public final int lifeTime;
    public final double range;

    public double lastX = 0d, lastY = 0d, lastZ = 0d;

    public final PlayerEntity target;

    public final boolean isAdvanced;

    private final List<BlockPos> blockPosBuffer = new ArrayList<>();

    /** For the entity type (never spawned this way). */
    public HandlerEntity(EntityType<? extends HandlerEntity> type, World world) {
        super(type, world);
        lifeTime = 0;
        range = 0;
        target = null;
        isAdvanced = false;
    }

    public HandlerEntity(PlayerEntity _target, int _time, double _range, boolean _advanced) {
        super(ACEntities.MINE_DETECT_HANDLER, _target.getWorld());
        lifeTime = _time;
        range = Math.min(_range, 28);
        target = _target;
        isAdvanced = _advanced;

        ignoreCameraFrustum = true;
        setPosition(target.getX(), target.getY(), target.getZ());
    }

    @Override
    public boolean shouldRenderInPass(int pass) { return pass == 1; }

    @Override
    protected void onFirstUpdate() { updateBlocks(); }

    @Override
    public void tick() {
        if (target == null) {
            discard();
            return;
        }
        super.tick();

        setPosition(target.getX(), target.getY(), target.getZ());
        if (age % 5 == 0)
            updateBlocks();

        if(age > lifeTime) {
            discard();
        }
    }

    private void updateBlocks() {
        final int LIMIT = 8400; // 20^3 = 64000, this would be fairly abundant
        WorldUtils.getBlocksWithin(blockPosBuffer, this, range, LIMIT, blockFilter);

        aliveSims.clear();
        for (BlockPos bp : blockPosBuffer) {
            aliveSims.add(new MineElem(bp.getX(), bp.getY(), bp.getZ(),
                isAdvanced ? Math.min(3, cn.lambdalib2.event.forge.ForgeHooks.getHarvestLevel(getWorld().getBlockState(bp)) + 1) : 0));
        }

        lastX = getX();
        lastY = getY();
        lastZ = getZ();
    }


    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {}
}
