package cn.academy.entity;

import cn.academy.client.render.entity.ray.RendererRayComposite;
import cn.academy.client.render.particle.MdParticleFactory;
import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * (client only) getWidth of 1.12 is {@link #getRayWidth()}.
 */
public class EntityMdRaySmall extends EntityRayBase {

    public EntityMdRaySmall(EntityType<? extends EntityMdRaySmall> type, World world) {
        super(type, world);
        this.blendInTime = 200;
        this.blendOutTime = 400;
        this.life = 14;
        this.length = 15.0;
    }

    public EntityMdRaySmall(World world) {
        this(ACEntities.MD_RAY_SMALL, world);
    }

    @Override
    protected void onFirstUpdate() {
        super.onFirstUpdate();
        ACSounds.playClient(getWorld(), getX(), getY(), getZ(), "md.ray_small", SoundCategory.AMBIENT, 0.8f, 1.0f);
    }

    @Override
    public void tick() {
        super.tick();
        Particle p = MdParticleFactory.INSTANCE.next(getWorld(),
//            new Motion3D(this, true).move(RandUtils.ranged(0, 10)).getPosVec(),
                VecUtils.lookingPos(this, RandUtils.ranged(0, 10)),
            new Vec3d(RandUtils.ranged(-.015, .015), RandUtils.ranged(-.015, .015), RandUtils.ranged(-.015, .015)));
        getWorld().spawnEntity(p);
    }

    @Override
    public double getRayWidth() {
        long dt = getDeltaTime();
        int blendTime = 500;
        if(dt > this.life * 50 - blendTime) {
            double timeFactor = MathUtils.clampd(0, 1, (double) (dt - (this.life * 50 - blendTime)) / blendTime);
            return 1 - timeFactor;
        }

        return 1.0;
    }

    /* @RegEntityRender(EntityMdRaySmall.class) */
    public static class SmallMdRayRender extends RendererRayComposite {

        public SmallMdRayRender(EntityRendererFactory.Context manager) {
            super(manager, "mdray_small");
            this.cylinderIn.width = 0.03;
            this.cylinderIn.color.set(216, 248, 216, 230);

            this.cylinderOut.width = 0.045;
            this.cylinderOut.color.set(106, 242, 106, 50);

            this.glow.width = 0.3;
            this.glow.color.setAlpha(Colors.f2i(0.5f));
        }

    }
}
