package cn.academy.entity;

import cn.academy.client.render.entity.ray.RendererRayComposite;
import cn.academy.client.render.particle.MdParticleFactory;
import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * (client only)
 */
public class EntityMDRay extends EntityRayBase {

    public EntityMDRay(EntityType<? extends EntityMDRay> type, World world) {
        super(type, world);
    }

    public EntityMDRay(PlayerEntity spawner, double length) {
        super(ACEntities.MD_RAY, spawner);
        // getPositionEyes(1) / getPositionVector of 1.12
        Vec3d start = VecUtils.add(spawner.getCameraPosVec(1F), spawner.getRotationVector()),
                end = VecUtils.add(spawner.getPos(), VecUtils.multiply(spawner.getRotationVector(), length));
        this.setFromTo(start, end);
        this.blendInTime = 200;
        this.blendOutTime = 700;
        this.life = 50;
        this.length = length;
    }

    @Override
    public void tick() {
        super.tick();
        if(RandUtils.nextDouble() < 0.8) {
            Particle p = MdParticleFactory.INSTANCE.next(getWorld(),
//                    new Motion3D(this, true).move(RandUtils.ranged(0, 10)).getPosVec(),
                    VecUtils.lookingPos(this, RandUtils.ranged(0, 10)),
                    new Vec3d(RandUtils.ranged(-.03, .03), RandUtils.ranged(-.03, .03), RandUtils.ranged(-.03, .03)));
            getWorld().spawnEntity(p);
        }
    }

    /* @RegEntityRender(EntityMDRay.class) */
    public static class MDRayRender extends RendererRayComposite {

        public MDRayRender(EntityRendererFactory.Context manager) {
            super(manager, "mdray");
            this.cylinderIn.width = 0.17;
            this.cylinderIn.color.set(216, 248, 216, 230);

            this.cylinderOut.width = 0.22;
            this.cylinderOut.color.set(106, 242, 106, 50);

            this.glow.width = 1.5;
            this.glow.color.setAlpha(Colors.f2i(0.8f));
        }

    }
}
