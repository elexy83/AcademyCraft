package cn.academy.client.render.misc;

import cn.academy.Resources;
import cn.lambdalib2.particle.Particle;
import cn.lambdalib2.particle.ParticleFactory;
import cn.lambdalib2.util.RandUtils;
import net.minecraft.world.World;
import cn.lambdalib2.util.Side;

/**
 * @author WeAthFolD
 *
 */
public class TPParticleFactory extends ParticleFactory
{

    public static TPParticleFactory instance;

    static Particle template;

    /** @SideOnly(CLIENT) @StateEventCallback(priority = -100) postInit(FMLPostInitializationEvent) */
    public static void postInit() {
        template = new Particle((net.minecraft.world.World) null);
        template.texture = Resources.getTexture("effects/tp_particle");
        template.size = 0.1f;
        template.hasLight = false;
        template.color.set(255, 255, 255, 255);

        instance = new TPParticleFactory();
    }

    public TPParticleFactory() {
        super(template);
    }

    @Override
    public Particle next(World world) {
        Particle ret = super.next(world);
        ret.size = RandUtils.rangef(0.1f, 0.2f);
        ret.color.setAlpha(RandUtils.rangei(153, 204));
        ret.fadeAfter(20, 20);
        return ret;
    }

}