package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.academy.ability.vanilla.hydrohand.entity.EntityTyphoon;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * Typhoon (Hydro Hand, level 4): 3 serpents are lost for good to raise a typhoon at the aimed place for 30 seconds;
 * it pulls the entities to its center and hurts them.
 */
public class Typhoon extends Skill {

    public static final Typhoon INSTANCE = new Typhoon();

    private Typhoon() {
        super("typhoon", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    /** The ground under a point (up to 12 blocks below), else the point itself. */
    static Vec3d ground(World world, Vec3d at) {
        HitResult hit = world.raycast(new RaycastContext(at.add(0, 0.5, 0), at.add(0, -12, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, net.minecraft.block.ShapeContext.absent()));
        return hit.getType() == HitResult.Type.MISS ? at : hit.getPos();
    }

    public static class Ctx extends HydroContext.Press<Typhoon> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            if (!HydroHelper.checkSerpents(player, 3)) {
                return false;
            }
            Vec3d at = ground(player.getWorld(), HydroHelper.aimedPoint(player, lerp(20, 40)));
            if (!consume(lerp(90, 65), lerp(450, 320))) {
                return false;
            }
            HydroData data = data();
            data.lose(3, false, data.generation());
            // the three currents fly there and climb round the spot as the spout starts (8A): it starts when they arrive
            double dist = player.getPos().distanceTo(at);
            int delay = (int) Math.round(20 * (Math.max(0.5, Math.min(2.0, dist / 14)) + 0.3));
            float radius = lerp(3, 7);
            player.getWorld().spawnEntity(new EntityTyphoon(player.getWorld(), player, at, radius, lerp(2, 5), delay));
            HydroEffects.typhoon(player, at, 3, delay, radius);
            HydroHelper.play(player, HydroSounds.SWISH, 1.0f, 0.7f);
            HydroHelper.play(player, at, HydroSounds.WHIRL_FAR, 2.0f, 0.8f);
            ctx.setCooldown((int) lerp(800, 400));
            ctx.addSkillExp(0.012f);
            return false;
        }

    }

}
