package cn.academy.entity;

import cn.academy.client.render.misc.TPParticleFactory;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * Spawn a position mark indicating where the player would teleport to. To be used in teleporter skills.
 *
 * @author WeathFolD
 * <p>
 * (client only)
 */
public class EntityTPMarking extends EntityAdvanced implements IRenderPass {

    final AbilityData data;
    protected final PlayerEntity player;

    public boolean available = true;

    public EntityTPMarking(EntityType<? extends EntityTPMarking> type, World world) {
        super(type, world);
        data = null;
        player = null;
    }

    public EntityTPMarking(PlayerEntity player) {
        this(ACEntities.TP_MARKING, player);
    }

    protected EntityTPMarking(EntityType<? extends EntityTPMarking> type, PlayerEntity player) {
        super(type, player.getWorld());
        data = AbilityData.get(player);
        this.player = player;
        setPosition(player.getX(), player.getY(), player.getZ());
    }

    @Override
    public void tick() {
        super.tick();
        setPitch(player.getPitch());
        setYaw(player.getYaw());
        if (available && random.nextDouble() < 0.4) {
            TPParticleFactory.instance.setPosition(getX() + RandUtils.ranged(-1, 1), getY() + RandUtils.ranged(0.2, 1.6) - 1.6,
                    getZ() + RandUtils.ranged(-1, 1));
            TPParticleFactory.instance.setVelocity(RandUtils.ranged(-.03, .03), RandUtils.ranged(0, 0.05),
                    RandUtils.ranged(-.03, .03));

            getWorld().spawnEntity(TPParticleFactory.instance.next(getWorld()));
        }
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    public double getDist() {
        return this.squaredDistanceTo(player);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound p_70037_1_) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound p_70014_1_) {
    }

}
