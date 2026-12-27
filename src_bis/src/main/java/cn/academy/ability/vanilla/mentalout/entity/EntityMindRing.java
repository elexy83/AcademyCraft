package cn.academy.ability.vanilla.mentalout.entity;

import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * A glowing ring of Mental Out (client only effect, never saved): the "signal" received by a mind (rings facing the
 * camera), a ring on the ground, the halo of a frozen entity (a flat ring with orbiting stars) that follows it, the
 * stars in the eyes of a mind under control (like the star pupils of Misaki's victims in the anime), or the red
 * reticle on the common enemy.
 */
public class EntityMindRing extends Entity implements IRenderPass {

    public static final int STYLE_CAMERA = 0, STYLE_GROUND = 1, STYLE_HALO = 2, STYLE_EYES = 3, STYLE_RETICLE = 4;

    public int style = STYLE_CAMERA;
    /** ARGB */
    public int color = 0xFFFFC83C;
    public float startSize = 0.3f, endSize = 2.0f;
    /** Lifetime in ticks, after the delay. */
    public int life = 14;
    public int delay = 0;

    /** The followed entity (null: the ring stays where it was spawned). */
    public Entity follow;
    /** Offset above the followed entity: its height times followHeight, plus followExtra. */
    public double followHeight = 0.85, followExtra = 0.0;

    public EntityMindRing(EntityType<? extends EntityMindRing> type, World world) {
        super(type, world);
        this.noClip = true;
    }

    public EntityMindRing(World world) {
        this(ACEntities.MIND_RING, world);
    }

    public EntityMindRing following(Entity e, double heightFraction, double extra) {
        follow = e;
        followHeight = heightFraction;
        followExtra = extra;
        updateFollow();
        return this;
    }

    public double followY(Entity e) {
        return e.getHeight() * followHeight + followExtra;
    }

    private void updateFollow() {
        if (follow != null) {
            setPosition(follow.getX(), follow.getY() + followY(follow), follow.getZ());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (follow != null) {
            if (follow.isRemoved() || !follow.isAlive()) {
                discard();
                return;
            }
            updateFollow();
        }
        if (age > delay + life) {
            discard();
        }
    }

    /** @return the progress of the ring in [0, 1], negative before its delay */
    public float progress(float partialTicks) {
        float t = (age + partialTicks - delay) / life;
        return Math.min(1.0f, t);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {}

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
