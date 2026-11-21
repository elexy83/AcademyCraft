package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.academy.ability.context.DelegateState;
import cn.academy.ability.context.IStateProvider;
import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;

import static cn.lambdalib2.util.MathUtils.lerpf;
import static cn.lambdalib2.util.VecUtils.add;
import static cn.lambdalib2.util.VecUtils.multiply;
import static cn.lambdalib2.util.VecUtils.subtract;

/**
 * object PlasmaCannonContext + class PlasmaCannonContext of PlasmaCannon.scala.
 * <p>
 * The explosion is built by hand like 1.12's (doExplosionA = collectBlocksAndDamageEntities, doExplosionB =
 * affectWorld; damagesTerrain = blocks destroyed with the 1 / size drop chance): 1.21's affectWorld only plays the
 * explosion sound on the client, so the server plays it as 1.12's doExplosionB did. As in 1.12, no explosion
 * particle is shown (server side particles do nothing).
 * <p>
 * Kept from the original: the server doesn't check the charge time; both explosion conditions of a tick may explode
 * twice; the explosion damages every entity around the destination, the player too.
 */
public class PlasmaCannonContext extends Context<PlasmaCannon> implements IStateProvider {

    static final String MSG_PERFORM = "perform";
    static final String MSG_STATECHG = "state_change";
    static final String MSG_SYNCPOS = "sync_pos";

    public static final int STATE_CHARGING = 0;
    public static final int STATE_GO = 1;

    public static final int MOVING_SPEED = 1;

    int localTicker = 0;
    int syncTicker = 0;

    public int state = STATE_CHARGING;

    public Vec3d chargePosition = add(player.getPos(), new Vec3d(0.0, 15.0, 0.0));
    public Vec3d destination = null;

    private final float chargeTime = lerpf(60, 30, ctx.getSkillExp());
    private final float overloadToKeep = lerpf(500, 400, ctx.getSkillExp());
    private float overloadKeep = 0f;

    public PlasmaCannonContext(PlayerEntity p) {
        super(p, PlasmaCannon.INSTANCE);
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    void l_keyUp() {
        if (localTicker >= chargeTime) {
            sendToServer(MSG_PERFORM);
        } else {
            terminate();
        }
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    void l_keyAbort() {
        terminate();
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    void l_tick() {
        if (isLocal()) {
            localTicker += 1;

            if (state == STATE_CHARGING && localTicker < chargeTime) {
                tryConsume();
            }

            if (state == STATE_CHARGING && localTicker == (int) chargeTime) {
                ACSounds.playClient(player, "vecmanip.plasma_cannon_t", SoundCategory.AMBIENT, 0.5f);
            }
        }
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    void s_madeAlive() {
        ctx.consume(overloadToKeep, 0);
        overloadKeep = ctx.cpData.getOverload();
    }

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    void s_perform() {
        ctx.addSkillExp(0.008f);

        destination = Raytrace.getLookingPos(player, 100, EntitySelectors.living()).getLeft();
        state = STATE_GO;
        localTicker = 0;
        ctx.setCooldown((int) lerpf(1000, 600, ctx.getSkillExp()));
        sendToClient(MSG_STATECHG, destination);
    }

    @Listener(channel=MSG_STATECHG, side={Side.CLIENT})
    void c_stateChange(Vec3d dest) {
        state = STATE_GO;
        destination = dest;
    }

    @Listener(channel=MSG_SYNCPOS, side={Side.CLIENT})
    void c_syncPos(Vec3d pos) {
        chargePosition = pos;
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    void s_tick() {
        if (ctx.cpData.getOverload() < overloadKeep) ctx.cpData.setOverload(overloadKeep);
        localTicker += 1;

        if (state == STATE_CHARGING) {
            if (localTicker < chargeTime) {
                if (!tryConsume()) {
                    terminate();
                }
            }
        } else if (state == STATE_GO) {
            Vec3d lastPos = chargePosition;

            tryMove();

            if (Raytrace.perform(world(), lastPos, chargePosition).typeOfHit != RayTraceResult.Type.MISS) {
                explode();
            }

            if (localTicker >= 240 || chargePosition.distanceTo(destination) < 1.5) {
                explode();
            }

            if (syncTicker == 0) {
                syncTicker = 5;
                sendToClient(MSG_SYNCPOS, chargePosition);
            } else {
                syncTicker -= 1;
            }
        }
    }

    private void explode() {
        World world = world();
        for (Entity entity : WorldUtils.getEntities(world,
            destination.x, destination.y, destination.z,
            10, EntitySelectors.everything())) {
            ctx.attack(entity, lerpf(80, 150, ctx.getSkillExp()));
            entity.timeUntilRegen = -1;
        }

        Explosion explosion = new Explosion(world, player,
            destination.x, destination.y, destination.z,
            lerpf(12.0f, 15.0f, ctx.getSkillExp()), false, Explosion.DestructionType.DESTROY_WITH_DECAY);
        //explosion.isSmoking = true

        if (ctx.canBreakBlock(world())) {
            explosion.collectBlocksAndDamageEntities();
        }
        world.playSound(null, destination.x, destination.y, destination.z, SoundEvents.ENTITY_GENERIC_EXPLODE,
            SoundCategory.BLOCKS, 4.0F, (1.0F + (world.random.nextFloat() - world.random.nextFloat()) * 0.2F) * 0.7F);
        explosion.affectWorld(true);

        terminate();
    }

    boolean tryConsume() {
        float cp = lerpf(18, 25, ctx.getSkillExp());

        return ctx.consume(0, cp);
    }

    @Override
    public DelegateState getState() {
        if (state == STATE_CHARGING)
            return localTicker < chargeTime ? DelegateState.CHARGE : DelegateState.ACTIVE;
        else
            return DelegateState.ACTIVE;
    }

    void tryMove() {
        Vec3d rawDelta = subtract(destination, chargePosition);
        if (rawDelta.length() < 1) return;

        Vec3d delta = multiply(rawDelta.normalize(), MOVING_SPEED);
        chargePosition = add(chargePosition, delta);
    }

}
