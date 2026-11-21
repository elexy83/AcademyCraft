package cn.lambdalib2.particle;

import cn.lambdalib2.particle.decorators.ParticleDecorator;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Port of LambdaLib2 ParticleFactory (client only).
 */
public class ParticleFactory extends ParticleFactoryBase {

    public final Particle template;
    private List<ParticleDecorator> decorators = new ArrayList<>();

    double px, py, pz;
    double vx, vy, vz;

    public ParticleFactory(Particle _template) {
        template = _template;
    }

    public void addDecorator(ParticleDecorator dec) {
        decorators.add(dec);
    }

    public void setPosition(double x, double y, double z) {
        px = x;
        py = y;
        pz = z;
    }

    public void setVelocity(double x, double y, double z) {
        vx = x;
        vy = y;
        vz = z;
    }

    @Override
    public Particle next(World world) {
        Particle p = this.queryParticle(world);
        p.fromTemplate(template);
        p.setPosition(px, py, pz);
        p.setVelocity(vx, vy, vz);

        for (ParticleDecorator pd : decorators)
            pd.decorate(p);

        return p;
    }

    public Particle next(World world, Vec3d position, Vec3d velocity) {
        px = position.x;
        py = position.y;
        pz = position.z;
        vx = velocity.x;
        vy = velocity.y;
        vz = velocity.z;
        return next(world);
    }

}
