package cn.academy.ability.vanilla.darkmatter.entity;

import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DarkMatterData;
import cn.academy.ability.vanilla.darkmatter.client.WingState;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * The wings of a Dark Matter player (client only effect, never saved): follows him while his wings are out and draws
 * them (and the sphere being formed, the sunlight cone). Spawned by DMClient. When they are folded away, it stays
 * while the wings close and the flakes they left in the air fall (WingsRender).
 */
public class EntityWings extends Entity implements IRenderPass {

    public PlayerEntity player;

    /** The current wing animation (DMEffects.ACTION_*, -1: none) and when it started (client time). */
    public int action = -1;
    public double actionStart;
    /** Client time when the sphere being formed was first seen, 0 if none. */
    public double sphereSince;
    /** Where the wings of Wing Lance strike (world position), during its animation. */
    public net.minecraft.util.math.Vec3d lanceTo;
    /** The animation of the wings (springs), driven by WingsRender. */
    public final WingState state = new WingState();
    /** Client time when the wings were folded away, negative while they are out. */
    public double vanishStart = -1;
    /** How long it stays after the wings have vanished: the last flakes of the folding away fall for up to 1.8 s. */
    private static final double LINGER = 1.9;

    public EntityWings(EntityType<? extends EntityWings> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    public EntityWings(World world, PlayerEntity player) {
        this(ACEntities.WINGS, world);
        this.player = player;
        follow();
    }

    private void follow() {
        setPosition(player.getX(), player.getY(), player.getZ());
    }

    /** Starts a wing animation now. */
    public void startAction(int action) {
        this.action = action;
        this.actionStart = GameTimer.getTime();
    }

    @Override
    public void tick() {
        super.tick();
        if (player == null || player.isRemoved()) {
            discard();
            return;
        }
        double now = GameTimer.getTime();
        if (DarkMatterData.get(player).wings) {
            if (vanishStart >= 0) { // deployed again while folding away
                vanishStart = -1;
                startAction(DMEffects.ACTION_DEPLOY);
            }
        } else if (vanishStart < 0) {
            vanishStart = now;
        } else if (now - vanishStart > WingState.VANISH_TIME + LINGER) {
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
