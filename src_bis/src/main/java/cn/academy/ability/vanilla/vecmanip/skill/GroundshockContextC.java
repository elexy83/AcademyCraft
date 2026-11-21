package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.ability.vanilla.generic.client.effect.SmokeEffect;
import cn.academy.ability.vanilla.util.HandlerLifePeroidEvent;
import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;

import static cn.academy.ability.vanilla.vecmanip.skill.GroundshockContext.MSG_PERFORM;
import static cn.lambdalib2.util.RandUtils.nextDouble;
import static cn.lambdalib2.util.RandUtils.nextFloat;
import static cn.lambdalib2.util.RandUtils.rangei;
import static cn.lambdalib2.util.RandUtils.ranged;

/**
 * class GroundshockContextC of Groundshock.scala (client only).
 * <p>
 * The BLOCK_CRACK particles (spawnEffectParticle, block id = the block's default state) are block dust particles of
 * that state, tinted for the affected block (setBlockPos), added directly like 1.12. 1.21 has no particle for air.
 * Kept from the original: the smoke spawn result is printed to the standard output.
 */
@RegClientContext(GroundshockContext.class)
public class GroundshockContextC extends ClientContext {

    private final GroundshockContext par;

    public GroundshockContextC(GroundshockContext par) {
        super(par);
        this.par = par;
    }

    @Listener(channel=MSG_PERFORM, side={Side.CLIENT})
    void c_perform(int[][] affectedBlocks) {
        if (isLocal()) {
            par.consume();

            // Starts a coroutine that make player's look direction slash down.
            MinecraftForge.EVENT_BUS.register(new HandlerLifePeroidEvent(4) {
                @Override
                public boolean onTick() {
                    player.setPitch(player.getPitch() + 3.4f);
                    return true;
                }

                @Override
                public void onDeath() {
                    MinecraftForge.EVENT_BUS.unregister(this);
                }
            });
        }

        ACSounds.playClient(player, "vecmanip.groundshock", SoundCategory.AMBIENT, 2);

        for (int[] arr : affectedBlocks) {
            BlockPos pt = new BlockPos(arr[0], arr[1], arr[2]);
            for (int i = 0, n = rangei(4, 8); i < n; ++i) {
                BlockState is = world().getBlockState(pt);

                BlockState particleState = is.getBlock().getDefaultState();
                if (!particleState.isAir() && !particleState.isOf(Blocks.MOVING_PISTON) &&
                    particleState.hasBlockBreakParticles()) {
                    BlockDustParticle particle = new BlockDustParticle((ClientWorld) world(),
                        pt.getX() + nextDouble(), pt.getY() + 1 + nextDouble() * 0.5 + 0.2, pt.getZ() + nextDouble(),
                        ranged(-0.2, 0.2), 0.1 + nextDouble() * 0.2, ranged(-0.2, 0.2),
                        particleState, pt);
                    MinecraftClient.getInstance().particleManager.addParticle(particle);
                }
            }

            if (nextFloat() < 0.5f) {
                SmokeEffect eff = new SmokeEffect(world());
                double px = pt.getX() + 0.5 + ranged(-.3, .3), py = pt.getY() + 1 + ranged(0, 0.2),
                    pz = pt.getZ() + 0.5 + ranged(-.3, .3);
                double vx = ranged(-.03, .03), vy = ranged(.03, .06), vz = ranged(-.03, .03);

                eff.forceSpawn = true;
                eff.setPosition(px, py, pz);
                eff.setVelocity(vx, vy, vz);
                System.out.print(world().spawnEntity(eff));
            }
        }
    }

}
