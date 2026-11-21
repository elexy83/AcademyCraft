package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.ClientRuntime.IActivateHandler;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.vecmanip.client.effect.StormWingEffect;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;

import static cn.academy.ability.vanilla.vecmanip.skill.StormWingContext.KEY_GROUP;
import static cn.lambdalib2.util.RandUtils.ranged;

/**
 * class StormWingContextC of StormWing.scala (client only).
 * <p>
 * MyDustParticle (a ParticleBlockDust: the digging particle with its exact velocity) is a block dust particle whose
 * velocity is set back to the given one.
 */
@RegClientContext(StormWingContext.class)
public class StormWingContextC extends ClientContext {

    private final StormWingContext par;

    private IActivateHandler activateHandler;

    private FollowEntitySound loopSound;

    public StormWingContextC(StormWingContext par) {
        super(par);
        this.par = par;
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void l_makeAlive() {
        if (isLocal()) {
            activateHandler = new IActivateHandler() {
                @Override
                public boolean handles(PlayerEntity player) {
                    return true;
                }

                @Override
                public String getHint() {
                    return IActivateHandler.ENDSPECIAL;
                }

                @Override
                public void onKeyDown(PlayerEntity player) {
                    terminate();
                }
            };
            clientRuntime().addActivateHandler(activateHandler);
        }
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void l_terminate() {
        if (isLocal()) {
            clientRuntime().clearKeys(KEY_GROUP);
            clientRuntime().removeActiveHandler(activateHandler);
        }
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.CLIENT})
    private void c_makealive() {
        world().spawnEntity(new StormWingEffect(par));

        loopSound = new FollowEntitySound(player, "vecmanip.storm_wing", SoundCategory.AMBIENT).setLoop();
        ACSounds.playClient(loopSound);
    }

    @Listener(channel=MSG_TERMINATED, side={Side.CLIENT})
    private void c_terminate() {
        loopSound.stop();
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_tick() {
        for (int i = 0; i < 12; ++i) { // Particles that surround the player
            double theta = ranged(0, Math.PI * 2);
            double phi = ranged(-Math.PI, Math.PI);
            double r = ranged(3, 8);

            double rzx = r * Math.sin(phi);
            double cth = Math.cos(theta), sth = Math.sin(theta);
            double dx = rzx * cth, dy = r * Math.cos(phi), dz = rzx * sth;

            MyDustParticle particle = new MyDustParticle((ClientWorld) world(),
                player.getX() + dx, player.getY() + dy, player.getZ() + dz,
                sth * 0.7f, ranged(-0.01f, 0.05f), -cth * 0.7f,
                Blocks.DIRT.getDefaultState(), player.getBlockPos());
            MinecraftClient.getInstance().particleManager.addParticle(particle);
        }
    }

    static class MyDustParticle extends BlockDustParticle {

        MyDustParticle(ClientWorld world, double x, double y, double z,
                       double vx, double vy, double vz, BlockState state, BlockPos pos) {
            super(world, x, y, z, vx, vy, vz, state, pos);
            // ParticleBlockDust
            this.velocityX = vx;
            this.velocityY = vy;
            this.velocityZ = vz;

            gravityStrength = .02f;
            scale(.5f);
        }

    }

}
