package cn.academy.ability.vanilla.hydrohand.entity;

import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * The water serpents of a player (client only effect, never saved): follows him while his HydroData is active and
 * draws what his serpents are doing (orbiting, armor, vortex, forming sphere, drill). Spawned by HydroClient.
 */
public class EntitySerpents extends Entity implements IRenderPass {

    public PlayerEntity player;

    /** Client time when the sphere being formed was first seen (for its growth), 0 if none. */
    public double sphereSince;

    public EntitySerpents(EntityType<? extends EntitySerpents> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntitySerpents(World world, PlayerEntity player) {
        this(ACEntities.SERPENTS, world);
        this.player = player;
        follow();
    }

    private void follow() {
        setPosition(player.getX(), player.getY(), player.getZ());
    }

    @Override
    public void tick() {
        super.tick();
        if (player == null || player.isRemoved() || !HydroData.get(player).active) {
            discard();
            return;
        }
        follow();
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {}

    @Override
    public boolean shouldRender(double distance) {
        return distance < 96 * 96;
    }

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
