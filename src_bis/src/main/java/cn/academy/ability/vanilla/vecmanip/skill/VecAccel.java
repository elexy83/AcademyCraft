package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Vec Accel — VecManip level 2.
 * Hold key to charge (up to 20 ticks for max power); release launches the player
 * in their look direction. Requires being near ground unless exp ≥ 0.5.
 *
 * Port of VecAccel.scala (Forge 1.12.2).
 * Simplified: ParabolaEffect particle not ported; launch applied server-side.
 *
 * Parameters:
 *   consumption = lerp(120, 80, exp)
 *   overload    = lerp(30, 15, exp)
 *   cooldown    = lerp(80, 50, exp)
 *   speed       = sin(lerp(0.4, 1.0, min(1, serverTicks/20))) * 2.5
 *   groundIgnore at exp >= 0.5
 */
public class VecAccel extends Skill {

    public static final VecAccel INSTANCE = new VecAccel();

    private static final double MAX_VELOCITY = 2.5;
    private static final int    MAX_CHARGE   = 20;

    private VecAccel() { super("vec_accel", 2); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new VAContext(p, this));
    }

    public static class VAContext extends Context<VecAccel> {

        private static final String MSG_PERFORM = "perform";

        private int     serverTicks = 0;
        private boolean canPerform  = false;

        public VAContext(PlayerEntity p, VecAccel s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_TICK,     args -> { if (!isRemote()) serverTicks++; });
            listen(MSG_KEYTICK,  args -> { if (isRemote())  canPerform = checkCanPerform(); });
            listen(MSG_KEYUP,    args -> {
                if (isRemote()) {
                    if (canPerform) sendToServer(MSG_PERFORM);
                    else terminate();
                }
            });
            listen(MSG_KEYABORT, args -> { if (isRemote()) terminate(); });
            listen(MSG_PERFORM,  args -> { if (!isRemote()) s_perform(); });
        }

        private boolean checkCanPerform() {
            float exp = AbilityData.get(player).getSkillExp(skill);
            if (exp >= 0.5f) return true;
            Vec3d p0 = player.getPos();
            Vec3d p1 = p0.add(0, -2, 0);
            HitResult res = player.getWorld().raycast(new RaycastContext(
                    p0, p1, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            return res.getType() != HitResult.Type.MISS;
        }

        private void s_perform() {
            float exp     = AbilityData.get(player).getSkillExp(skill);
            float overload = lerp(30, 15, exp);
            float cp      = lerp(120, 80, exp);

            if (!CPData.get(player).perform(overload, cp)) {
                terminate();
                return;
            }

            double prog  = lerp(0.4, 1.0, Math.min(1.0, serverTicks / (double) MAX_CHARGE));
            double speed = Math.sin(prog) * MAX_VELOCITY;
            Vec3d  dir   = player.getRotationVec(1.0f).normalize();

            player.setVelocity(dir.x * speed, dir.y * speed, dir.z * speed);
            player.velocityModified = true;
            player.fallDistance = 0;

            AbilityData.get(player).addSkillExp(player, skill, 0.002f);
            CooldownData.of(player).set(skill, (int) lerp(80, 50, exp));
            terminate();
        }

        private static float  lerp(float a, float b, float t)   { return a + (b - a) * Math.max(0, Math.min(1, t)); }
        private static double lerp(double a, double b, double t) { return a + (b - a) * Math.max(0, Math.min(1, t)); }
    }
}
