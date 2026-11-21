package cn.academy.entity;

import cn.academy.Resources;
import cn.academy.client.render.entity.ray.RendererRayComposite;
import cn.academy.client.render.particle.MdParticleFactory;
import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * (client only)
 */
public class EntityMineRayExpert extends EntityRayBase {

    public static ExpertRayRenderer renderer;

    public EntityMineRayExpert(EntityType<? extends EntityMineRayExpert> type, World world) {
        super(type, world);
    }

    public EntityMineRayExpert(PlayerEntity _player) {
        super(ACEntities.MINE_RAY_EXPERT, _player);
        this.blendInTime = 200;
        this.blendOutTime = 400;
        this.life = 233333;
        this.length = 15.0;
        updatePos();
    }

    @Override
    public void tick() {
        super.tick();
        updatePos();
        PlayerEntity player = getPlayer();
        if(RandUtils.nextDouble() < 0.6) {
            Particle p = MdParticleFactory.INSTANCE.next(getWorld(),
//                    new Motion3D(this, true).move(RandUtils.ranged(0, 10)).getPosVec(),
                    VecUtils.lookingPos(player, RandUtils.ranged(0, 10)),
                    new Vec3d(RandUtils.ranged(-.03, .03), RandUtils.ranged(-.03, .03), RandUtils.ranged(-.03, .03)));
            getWorld().spawnEntity(p);
        }
    }

    private void updatePos() {
        PlayerEntity player = getPlayer();
        Vec3d end = VecUtils.lookingPos(player, 15);
        this.setFromTo(player.getX(), player.getY() + 1.55, player.getZ(), end.x, end.y, end.z);
    }

    /* @RegEntityRender(EntityMineRayExpert.class) */
    public static class ExpertRayRenderer extends RendererRayComposite {

        public ExpertRayRenderer(EntityRendererFactory.Context manager) {
            super(manager, "mdray_expert");
            this.cylinderIn.width = 0.045;
            this.cylinderIn.color.set(216, 248, 216, 230);

            this.cylinderOut.width = 0.056;
            this.cylinderOut.color.set(106, 242, 106, 50);

            this.glow.width = 0.5;
            this.glow.color.setAlpha(Colors.f2i(0.7f));
        }

        @Override
        public void doRender(Entity ent, double x,
                double y, double z, float a, float b) {
            this.cylinderIn.width = 0.045;
            this.cylinderIn.color.set(216, 248, 216, 180);

            this.cylinderOut.width = 0.056;
            this.cylinderOut.color.set(106, 242, 106, 50);

            this.glow.color.setAlpha(Colors.f2i(0.5f));
            super.doRender(ent, x, y, z, a ,b);
        }

    }
}
