package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.context.Context;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import static cn.lambdalib2.util.MathUtils.lerpf;
import static cn.lambdalib2.util.VecUtils.entityHeadPos;
import static cn.lambdalib2.util.VecUtils.multiply;
import static cn.lambdalib2.util.VecUtils.subtract;

/**
 * object ShockContext + class ShockContext of DirectedShock.scala.
 * <p>
 * Kept from the original: the knockback's z motion uses the y component.
 * <p>
 * Port fix (multiplayer tests): a player whose Vector Reflection is on is not knocked back (the reflection absorbs
 * the blow, and VecReflectionContext was made to cancel the knockback of the attacks it absorbs).
 */
public class ShockContext extends Context<DirectedShock> {

    static final String MSG_PERFORM = "perform";
    static final String MSG_GENERATE_EFFECT = "gen_eff";

    private final int MIN_TICKS = 6;
    private final int MAX_ACCEPTED_TICKS = 50;
    private final int MAX_TOLERANT_TICKS = 200;
    private final int PUNCH_ANIM_TICKS = 6;

    private int ticker = 0;

    private boolean punched = false;
    private int punchTicker = 0;

    private final float damage = lerpf(7, 15, ctx.getSkillExp());

    public ShockContext(PlayerEntity p) {
        super(p, DirectedShock.INSTANCE);
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    void l_keyUp() {
        if (ticker > MIN_TICKS && ticker < MAX_ACCEPTED_TICKS) {
            sendToServer(MSG_PERFORM, ticker);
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
            ticker += 1;
            if (ticker >= MAX_TOLERANT_TICKS) {
                terminate();
            }
            if (punched) {
                punchTicker += 1;
            }
            if (punched && punchTicker > PUNCH_ANIM_TICKS) {
                terminate();
            }
        }
    }

    @Listener(channel=MSG_PERFORM, side={Side.SERVER})
    void s_perform(int ticks) {
        sendToClient(MSG_PERFORM, ticks);

        if (consume()) {
            RayTraceResult trace = Raytrace.traceLiving(player, 3, EntitySelectors.living());
            if (trace != null && trace.typeOfHit == RayTraceResult.Type.ENTITY) {
                Entity entity = trace.entityHit;
                boolean reflects = VecReflection.reflects(entity);
                ctx.attack(entity, damage);
                if (!reflects) {
                    knockback(entity);
                }
                ctx.setCooldown((int) lerpf(60, 20, ctx.getSkillExp()));
                sendToClient(MSG_GENERATE_EFFECT, entity);
//                if (ctx.getSkillExp >= 0.5f) ACAdvancements.trigger(player, ACAdvancements.ac_milestone.ID)

                if (!reflects) {
                    Vec3d delta = multiply(subtract(entity.getPos(), player.getPos()).normalize(), 0.24);
                    entity.setVelocity(entity.getVelocity().add(delta));
                }

                ctx.addSkillExp(0.0035f);
            } else {
                ctx.addSkillExp(0.0010f);
            }
        }

        terminate();
    }

    @Listener(channel=MSG_GENERATE_EFFECT, side={Side.CLIENT})
    void c_effect(Entity ent) {
        if (!VecReflection.reflects(ent)) {
            knockback(ent);
        }
        punched = true;
    }

    private boolean consume() {
        float cp = lerpf(50, 100, ctx.getSkillExp());
        float overload = lerpf(18, 12, ctx.getSkillExp());

        return ctx.consume(overload, cp);
    }

    private void knockback(Entity targ) {
        if (ctx.getSkillExp() >= 0.25f) {
            Vec3d delta = subtract(entityHeadPos(player), entityHeadPos(targ));
            delta = delta.normalize();
            delta = new Vec3d(delta.x, delta.y - 0.6f, delta.z).normalize();

            targ.setPosition(targ.getX(), targ.getY() + 0.1, targ.getZ());
            targ.setVelocity(delta.x * -0.7f, delta.y * -0.7f, delta.y * -0.7f);
        }
    }

}
