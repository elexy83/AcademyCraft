package cn.academy.ability.vanilla.mentalout.entity;

import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * The zone of a Mental Out skill (client only effect, never saved): a golden field sphere that expands around the
 * caster up to the radius of the zone, then fades out (Common Enemy, Exterior).
 */
public class EntityMindField extends Entity implements IRenderPass {

    public float radius = 20;
    /** ARGB */
    public int color = 0xFFFFC83C;
    /** Ticks to reach the radius, and total lifetime. */
    public int growTicks = 14, life = 30;

    public EntityMindField(EntityType<? extends EntityMindField> type, World world) {
        super(type, world);
        this.noClip = true;
        // The sphere is much bigger than the entity: always rendered (no frustum culling on its small box)
        this.ignoreCameraFrustum = true;
    }

    public EntityMindField(World world) {
        this(ACEntities.MIND_FIELD, world);
    }

    @Override
    public void tick() {
        super.tick();
        if (age > life) {
            discard();
        }
    }

    @Override
    public boolean shouldRender(double distance) {
        return true;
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
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
