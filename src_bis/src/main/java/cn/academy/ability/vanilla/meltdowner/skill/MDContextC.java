package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.client.render.particle.MdParticleFactory;
import cn.academy.client.render.util.ACRenderingHelper;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.academy.entity.EntityMDRay;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.vanilla.meltdowner.skill.MDContext.*;
import static cn.lambdalib2.util.RandUtils.rangei;
import static cn.lambdalib2.util.RandUtils.ranged;

/**
 * class MDContextC of Meltdowner.scala (client only).
 * <p>
 * Kept from the original: the particles around the player loop over {@code rangei(2, 3) to 0}, an empty range.
 */
@cn.academy.ability.context.RegClientContext(MDContext.class)
public class MDContextC extends ClientContext {

    private int ticks = 0;

    private FollowEntitySound sound;

    public MDContextC(MDContext par) {
        super(par);
    }

    @Listener(channel=MSG_PERFORM, side={Side.CLIENT})
    private void c_perform(int ct, double length) {
        EntityMDRay ray = new EntityMDRay(ctx.player, length);
        ACSounds.playClient(ctx.player, "md.meltdowner", SoundCategory.PLAYERS, 0.5f);
        world().spawnEntity(ray);
    }

    @Listener(channel=MSG_REFLECTED, side={Side.CLIENT})
    private void c_reflected(Entity reflector) {
        Vec3d playerLook = ctx.player.getRotationVector().normalize();
        double distance = VecUtils.entityHeadPos(ctx.player).distanceTo(VecUtils.entityHeadPos(reflector));
        Vec3d spawnPos = VecUtils.add(VecUtils.entityHeadPos(ctx.player), VecUtils.multiply(playerLook, distance));
        EntityMDRay ray = new EntityMDRay(ctx.player, 10);
        ray.setPosition(spawnPos.x, spawnPos.y, spawnPos.z);
        world().spawnEntity(ray);
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void c_terminate() {
        if(isLocal()) ctx.player.getAbilities().setWalkSpeed(0.1f);
        sound.stop();
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void c_start() {
        sound = new FollowEntitySound(ctx.player, "md.md_charge", SoundCategory.AMBIENT).setVolume(1.0f);
        ACSounds.playClient(sound);
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_tick() {
        ticks += 1;
        if(isLocal()) ctx.player.getAbilities().setWalkSpeed(0.1f - ticks * 0.001f);
        // Particles surrounding player
        for(int count = rangei(2, 3); count <= 0; ++count) {
            double r = ranged(0.7, 1);
            double theta = ranged(0, Math.PI * 2);
            double h = ranged(-1.2, 0);
            Vec3d pos = VecUtils.add(new Vec3d(ctx.player.getX(), ctx.player.getY() + (ACRenderingHelper.isThePlayer(ctx.player) ? 0
                : 1.6), ctx.player.getZ()), new Vec3d(r * Math.sin(theta), h, r * Math.cos(theta)));
            Vec3d vel = new Vec3d(ranged(-.03, .03), ranged(.01, .05), ranged(-.03, .03));
            world().spawnEntity(MdParticleFactory.INSTANCE.next(world(), pos, vel));
        }
    }

}
