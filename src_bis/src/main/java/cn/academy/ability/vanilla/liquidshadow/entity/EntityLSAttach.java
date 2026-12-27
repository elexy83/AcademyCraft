package cn.academy.ability.vanilla.liquidshadow.entity;

import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.LiquidShadowData;
import cn.academy.ability.vanilla.liquidshadow.client.HammerAnim;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundCategory;
import net.minecraft.world.World;

/**
 * What the liquid metal of a Liquid Shadow player shapes around him (client only effect, never saved): the hammer being
 * charged then smashed, the javelin being aimed. Follows him; spawned by LSClient.
 */
public class EntityLSAttach extends Entity implements IRenderPass {

    public PlayerEntity player;
    /** Client times: the last impact of the hammer (0: none), when it was first seen raised, when the javelin was. */
    public double slamAt, hammerSince, javelinSince;
    /**
     * The hammer's blow (HammerAnim, client only): when it was swung, from which pose, the haft's angle at the impact;
     * when a charge stopped without a blow and how the hammer was then (it melts away); the sound of its melting.
     */
    public double swingAt, swingPitch, swingTheta, thetaHit, endAt, endPitch, endTheta, endForm;
    public boolean meltSounded;

    public EntityLSAttach(EntityType<? extends EntityLSAttach> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityLSAttach(World world, PlayerEntity player) {
        this(ACEntities.LS_ATTACH, world);
        this.player = player;
        follow();
    }

    private void follow() {
        setPosition(player.getX(), player.getY(), player.getZ());
    }

    /** Whether there is something to draw. */
    public boolean busy() {
        LiquidShadowData data = LiquidShadowData.get(player);
        double time = GameTimer.getTime();
        return data.hammer || data.javelin || time - slamAt < 0.8 || time - swingAt < HammerAnim.END ||
                time - endAt < 0.5;
    }

    @Override
    public void tick() {
        super.tick();
        if (player == null || player.isRemoved() || (!busy() && age > 10)) {
            discard();
            return;
        }
        follow();
        double time = GameTimer.getTime();
        HammerAnim.update(this, LiquidShadowData.get(player).hammer, time);
        // the hammer melting back into the hands after its blow (put away, 2C)
        if (swingAt > 0 && !meltSounded && time - swingAt >= HammerAnim.SLAM + HammerAnim.MELT_AT) {
            meltSounded = true;
            if (time - swingAt < HammerAnim.END) {
                getWorld().playSound(player.getX(), player.getY() + 1, player.getZ(), LSSounds.MELT,
                        SoundCategory.PLAYERS, 1.0f, 1.0f, false);
            }
        }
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

    /** Rendered with the opaque things (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }

}
