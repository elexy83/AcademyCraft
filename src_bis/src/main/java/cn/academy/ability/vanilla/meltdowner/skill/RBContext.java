package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.context.Context;
import cn.academy.entity.EntitySilbarn;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.WorldUtils;
import cn.lambdalib2.util.entityx.event.CollideEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.apache.commons.lang3.tuple.Pair;

import java.util.List;
import java.util.function.Predicate;

import static cn.lambdalib2.util.MathUtils.lerpf;
import static cn.lambdalib2.util.VecUtils.add;
import static cn.lambdalib2.util.VecUtils.multiply;

/**
 * class RBContext of RayBarrage.scala.
 * <p>
 * Kept from the original: the bounds of the scattered rays pass angles in degrees to rotateYaw / rotatePitch (which
 * take radians), and the pitch of an entity is computed from dz * dz + dz * dz.
 */
public class RBContext extends Context<RayBarrage> {

    public static final String MSG_START = "start";
    public static final String MSG_SYNC_SILBARN = "sync_silbarn";
    public static final String MSG_EXECUTE = "execute";

    public static final String MSG_EFFECT_PRERAY = "effect_preray";
    public static final String MSG_EFFECT_BARRAGE = "effect_barrage";

    private final double DISPLAY_RAY_DIST = 20;
    private final double RAY_DIST = 20;

    private boolean hit = false;
    private EntitySilbarn silbarn;

    public RBContext(PlayerEntity p) {
        super(p, RayBarrage.INSTANCE);
    }

    private float getPlainDamage(float exp) {
        return lerpf(25, 60, exp);
    }

    private float getScatteredDamage(float exp) {
        return lerpf(10, 18, exp);
    }

    @Listener(channel=MSG_KEYDOWN, side={Side.CLIENT})
    private void l_onKeyDown() {
        sendToServer(MSG_START);
    }

    @Listener(channel=MSG_SYNC_SILBARN, side={Side.CLIENT})
    private void c_sync_silbarn(EntitySilbarn _silbarn) {
        silbarn = _silbarn;
    }

    @Listener(channel=MSG_START, side={Side.SERVER})
    private void s_consume() {
        float exp = ctx.getSkillExp();

        RayTraceResult pos = Raytrace.traceLiving(player, DISPLAY_RAY_DIST);
        if(pos != null && pos.entityHit instanceof EntitySilbarn && !((EntitySilbarn) pos.entityHit).isHit()) {
            hit = true;
            silbarn = (EntitySilbarn) pos.entityHit;
        }

        sendToClient(MSG_SYNC_SILBARN, silbarn);

        float cp = lerpf(450, 380, exp);
        float overload = lerpf(300, 140, exp);
        if(!ctx.consume(overload, cp)) terminate();
        sendToSelf(MSG_EXECUTE);
    }

    @Listener(channel=MSG_EXECUTE, side={Side.SERVER})
    private void s_execute() {
        float exp = ctx.getSkillExp();

        double tx = .0;
        double ty = .0;
        double tz = .0;
        if(hit) {
            if(silbarn == null) return;
            tx = silbarn.getX();
            ty = silbarn.getY();
            tz = silbarn.getZ();
            // Post the collide event to make it break. Might a bit hacking
            silbarn.postEvent(new CollideEvent(new RayTraceResult(silbarn)));
            sendToClient(MSG_EFFECT_BARRAGE, silbarn);
            // Do the damage
            float range = 55;

            float yaw = player.getYaw();
            float pitch = player.getPitch();

            float minYaw = yaw - range / 2;
            float maxYaw = yaw + range / 2;

            float minPitch = pitch - range;
            float maxPitch = pitch + range;

            Predicate<Entity> selector = EntitySelectors.exclude(silbarn, player);

            Vec3d pos = player.getPos();
            Vec3d mo = player.getRotationVector();

            // rotateYaw / rotatePitch of 1.12
            Vec3d v0 = player.getPos();
            Vec3d v1 = add(multiply(mo.rotateY(minYaw).rotateX(minPitch), RAY_DIST), pos);
            Vec3d v2 = add(multiply(mo.rotateY(minYaw).rotateX(maxPitch), RAY_DIST), pos);
            Vec3d v3 = add(multiply(mo.rotateY(maxYaw).rotateX(maxPitch), RAY_DIST), pos);
            Vec3d v4 = add(multiply(mo.rotateY(maxYaw).rotateX(minPitch), RAY_DIST), pos);

            Box aabb = WorldUtils.minimumBounds(v0, v1, v2, v3, v4);
            List<Entity> list = WorldUtils.getEntities(player.getWorld(), aabb, selector);

            for (Entity e : list) {
                // Double check whether the entity is within range.
                double dx = e.getX() - player.getX();
                double dy = (e.getY() + e.getStandingEyeHeight()) - (player.getY() + player.getStandingEyeHeight());
                double dz = e.getZ() - player.getZ();

                float eyaw = -(float) (Math.atan2(dx, dz) * 180.0D / 3.141592653589793D);
                float epitch = -(float) (Math.atan2(dy, Math.sqrt(dz * dz + dz * dz)) * 180.0D / 3.141592653589793D);
                if(MathUtils.angleYawinRange(minYaw, maxYaw, eyaw) && (minPitch <= epitch && epitch <= maxPitch))
                    MDDamageHelper.attack(ctx, e, getScatteredDamage(exp));
            }
        } else {
            Pair<Vec3d, RayTraceResult> pres = Raytrace.getLookingPos(player, RAY_DIST);
            Vec3d pos = pres.getLeft();
            RayTraceResult result = pres.getRight();

            tx = pos.x;
            ty = pos.y;
            tz = pos.z;

            if(result != null && result.entityHit != null)
                MDDamageHelper.attack(ctx, result.entityHit, getPlainDamage(exp));
        }

        sendToClient(MSG_EFFECT_PRERAY, player.getX(), player.getY(), player.getZ(), tx, ty, tz, hit);

        ctx.setCooldown((int) lerpf(100, 40, exp));
        ctx.addSkillExp(.005f);
        terminate();
    }

}
