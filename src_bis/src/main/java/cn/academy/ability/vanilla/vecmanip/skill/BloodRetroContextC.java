package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.generic.client.effect.BloodSprayEffect;
import cn.academy.client.sound.ACSounds;
import cn.academy.entity.EntityBloodSplash;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.BlockSelectors;
import cn.lambdalib2.util.EntityLook;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.vanilla.vecmanip.skill.BloodRetroContext.MSG_PERFORM;
import static cn.lambdalib2.util.RandUtils.rangef;
import static cn.lambdalib2.util.RandUtils.rangei;
import static cn.lambdalib2.util.RandUtils.ranged;

/**
 * class BloodRetroContextC of BloodRetrograde.scala (client only).
 */
@RegClientContext(BloodRetroContext.class)
public class BloodRetroContextC extends ClientContext {

    public BloodRetroContextC(BloodRetroContext par) {
        super(par);
    }

    @Listener(channel=MSG_PERFORM, side={Side.CLIENT})
    private void c_perform(LivingEntity targ) {
        int splashes = rangei(6, 10);
        for (int i = 0; i < splashes; ++i) {
            EntityBloodSplash splash = new EntityBloodSplash(world());
            splash.setSize(rangef(1.4f, 1.8f));
            Vec3d dv = new Vec3d(ranged(-1, 1) * targ.getWidth(), ranged(0, 1) * targ.getHeight(), ranged(-1, 1) * targ.getWidth());
            Vec3d look = player.getRotationVector();
            splash.setPosition(targ.getX() + dv.x + look.x * 0.2,
                targ.getY() + dv.y + look.y * 0.2,
                targ.getZ() + dv.z + look.z * 0.2);
            world().spawnEntity(splash);
        }

        Vec3d headPos = targ.getPos().add(0, targ.getHeight() * 0.6, 0);
        for (int angle : new int[] { 0, 30, 45, 60, 80, -30, -45, -60, -80 }) {
            Vec3d look = new EntityLook(player.getHeadYaw() + rangef(-20, 20), angle).toVec3();
            RayTraceResult r = Raytrace.perform(world(),
                new Vec3d(headPos.x - look.x * 0.5, headPos.y - look.y * 0.5, headPos.z - look.z * 0.5),
                new Vec3d(headPos.x + look.x * 5, headPos.y + look.y * 5, headPos.z + look.z * 5),
                EntitySelectors.nothing(), BlockSelectors.filNormal);
            if (r != null && r.typeOfHit == RayTraceResult.Type.BLOCK) {
                int sprays = rangei(2, 3);
                for (int i = 0; i < sprays; ++i) {
                    BloodSprayEffect spray = new BloodSprayEffect(world(), r.getBlockPos(), r.sideHit.getId());
                    world().spawnEntity(spray);
                }
            }
        }

        ACSounds.playClient(player, "vecmanip.blood_retro", SoundCategory.AMBIENT, 1F);
    }

}
