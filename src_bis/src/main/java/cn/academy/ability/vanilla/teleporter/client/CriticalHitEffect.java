package cn.academy.ability.vanilla.teleporter.client;

import cn.academy.ability.vanilla.teleporter.util.TPSkillHelper.TPCritHitEvent;
import cn.academy.client.render.particle.FormulaParticleFactory;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * (client only)
 */
public class CriticalHitEffect {

    private CriticalHitEffect() {}

    /* @RegEventHandler */
    private static CriticalHitEffect instance = new CriticalHitEffect();

    /** RegEventHandler of the original (client) */
    public static void init() {
        MinecraftForge.EVENT_BUS.register(instance);
    }

    @SubscribeEvent
    public void onTPCritHit(TPCritHitEvent event) {
        World world = event.player.getWorld();
        Entity t = event.target;
        if (world.isClient) {
            int count = RandUtils.rangei(5, 8);
            while (count-- > 0) {
                double angle = RandUtils.ranged(0, Math.PI * 2);
                double r = RandUtils.ranged(t.getWidth() * .5, t.getWidth() * .7);
                double h = RandUtils.ranged(0, 1) * event.target.getHeight();

                world.spawnEntity(FormulaParticleFactory.instance.next(world,
                        new Vec3d(t.getX() + r * Math.sin(angle), t.getY() + h, t.getZ() + r * Math.cos(angle)),
                        VecUtils.multiply(VecUtils.random(), 0.03)));
            }
        }
    }

}
