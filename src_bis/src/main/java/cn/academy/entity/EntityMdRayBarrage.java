package cn.academy.entity;

import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.util.RandUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * (client only)
 */
public class EntityMdRayBarrage extends EntityRayBase {

    private SubRay[] subrays = new SubRay[0];

    public EntityMdRayBarrage(EntityType<? extends EntityMdRayBarrage> type, World world) {
        super(type, world);
    }

    public EntityMdRayBarrage(World world, double x, double y, double z, float yaw, float pitch) {
        super(ACEntities.MD_RAY_BARRAGE, world);

        setPosition(x, y, z);
        setYaw(yaw);
        setPitch(pitch);

        this.life = 50;

        // Init the subrays
        final float range = RandUtils.rangef(50, 60);
        int max = RandUtils.rangei(25, 30);

        subrays = new SubRay[max];
        for(int i = 0; i < max; ++i)
            subrays[i] = new SubRay(range);
    }

    @Override
    protected void onFirstUpdate() {
        super.onFirstUpdate();
        ACSounds.playClient(getWorld(), getX(), getY(), getZ(), "md.ray_small", SoundCategory.AMBIENT, 0.5f, 1.0f);
    }

    @Override
    public boolean needsViewOptimize() {
        return false;
    }

    /**
     * @RegEntityRender(EntityMdRayBarrage.class)
     * <p>
     * Fixed at the user's request (2026-11-12): the original only changed the current yaw / pitch for each sub ray,
     * not the previous ones, so the ray renderers interpolated each sub ray between the barrage's direction and its
     * own with the partial ticks: the sub rays swept out from the center every tick (they seemed to blink). The
     * previous rotation is offset too.
     */
    public static class BarrageRenderer extends EntityMdRaySmall.SmallMdRayRender {

        public BarrageRenderer(EntityRendererFactory.Context manager) {
            super(manager);
        }

        @Override
        public void doRender(Entity ent, double x,
                double y, double z, float a, float b) {
            EntityMdRayBarrage ray = (EntityMdRayBarrage) ent;
            ray.onRenderTick();

            float rYaw = ent.getYaw(), rPitch = ent.getPitch();
            float pYaw = ent.prevYaw, pPitch = ent.prevPitch;

            for(SubRay sr : ray.subrays) {
                ent.setYaw(rYaw + sr.yawOffset);
                ent.setPitch(rPitch + sr.pitchOffset);
                ent.prevYaw = pYaw + sr.yawOffset;
                ent.prevPitch = pPitch + sr.pitchOffset;
                this.plainDoRender(ent, x, y, z, a, b);
            }

            ent.setYaw(rYaw);
            ent.setPitch(rPitch);
            ent.prevYaw = pYaw;
            ent.prevPitch = pPitch;
        }

    }

    private class SubRay {

        float yawOffset;
        float pitchOffset;

        public SubRay(float max) {
            yawOffset = RandUtils.rangef(-max, max);
            pitchOffset = RandUtils.rangef(-max / 2, max / 2);
        }

    }
}
