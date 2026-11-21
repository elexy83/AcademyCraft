package cn.academy.entity;

import cn.academy.client.render.entity.ray.RendererRayComposite;
import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * (client only) Kept from the original: getWidth clamps with clampd(1, 0, x), which gives 1.
 */
public class EntityBarrageRayPre extends EntityRayBase {

    public EntityBarrageRayPre(EntityType<? extends EntityBarrageRayPre> type, World world) {
        super(type, world);
    }

    public EntityBarrageRayPre(World world, boolean hit) {
        super(ACEntities.BARRAGE_RAY_PRE, world);

        this.blendInTime = 200;
        this.blendOutTime = 400;
        this.life = hit ? 50 : 30;
        this.length = 15.0;
    }

    @Override
    protected void onFirstUpdate() {
        super.onFirstUpdate();
        ACSounds.playClient(getWorld(), getX(), getY(), getZ(), "md.ray_small", SoundCategory.AMBIENT, 0.8f, 1.0f);
    }

    @Override
    public double getRayWidth() {
        double dt = getDeltaTime();
        int blendTime = 500;
        if(dt > this.life * 50 - blendTime) {
            return 1 - MathUtils.clampd(1, 0, (dt - (this.life * 50 - blendTime)) / blendTime);
        }

        return 1.0;
    }

    /* @RegEntityRender(EntityBarrageRayPre.class) */
    public static class BRPRender extends RendererRayComposite {

        public BRPRender(EntityRendererFactory.Context manager) {
            super(manager, "mdray_small");
            this.cylinderIn.width = 0.045;
            this.cylinderIn.color.set(216, 248, 216, 230);

            this.cylinderOut.width = 0.052;
            this.cylinderOut.color.set(106, 242, 106, 50);

            this.glow.width = 0.4;
            this.glow.color.setAlpha(Colors.f2i(0.5f));
        }

    }
}
