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
public class EntityMineRayBasic extends EntityRayBase {

    public EntityMineRayBasic(EntityType<? extends EntityMineRayBasic> type, World world) {
        super(type, world);
    }

    public EntityMineRayBasic(PlayerEntity _player) {
        super(ACEntities.MINE_RAY_BASIC, _player);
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
        if(RandUtils.nextDouble() < 0.5) {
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
        this.setFromTo(player.getX(), player.getY() + player.getEyeHeight(EntityPose.STANDING) /* player.eyeHeight */, player.getZ(), end.x, end.y, end.z);
    }

    /* @RegEntityRender(EntityMineRayBasic.class) */
    public static class BasicMineRayRender extends RendererRayComposite {

        public BasicMineRayRender(EntityRendererFactory.Context manager) {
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
