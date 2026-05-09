package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Threatening Teleport — Teleporter level 1.
 * Teleports the player to behind the nearest entity within range 8.
 * If no entity found, short dash in look direction.
 *
 * Port from ThreateningTeleport.java (Forge 1.12.2) + Scala.
 * CP: lerp(80, 50, exp). Overload: lerp(35, 20, exp). Cooldown: lerp(30, 15, exp).
 */
public class ThreateningTeleport extends Skill {

    public static final ThreateningTeleport INSTANCE = new ThreateningTeleport();

    private ThreateningTeleport() { super("threatening_tp", 1); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new TTContext(p, this));
    }

    public static class TTContext extends Context<ThreateningTeleport> {

        static final String MSG_PERFORM = "perform";

        public TTContext(PlayerEntity p, ThreateningTeleport s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYDOWN, args -> { if (isRemote()) sendToServer(MSG_PERFORM); });
            listen(MSG_PERFORM, args -> { if (!isRemote()) s_perform(); });
        }

        private void s_perform() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float overload = lerp(35, 20, exp);
            float cp       = lerp(80, 50, exp);

            if (!CPData.get(player).perform(overload, cp)) { terminate(); return; }

            Vec3d dest = findDest(exp);
            player.teleport(dest.x, dest.y, dest.z, false);
            player.fallDistance = 0;

            AbilityData.get(player).addSkillExp(player, skill, 0.003f);
            CooldownData.of(player).set(skill, (int) lerp(30, 15, exp));
            sendToClient(MSG_PERFORM);
            terminate();
        }

        private Vec3d findDest(float exp) {
            double range = lerp(5, 8, exp);
            Box box = player.getBoundingBox().expand(range);
            List<Entity> nearby = player.getWorld().getOtherEntities(player, box,
                    e -> e instanceof LivingEntity && e.isAlive());
            if (!nearby.isEmpty()) {
                Entity target = nearby.get(0);
                // Teleport behind the target
                Vec3d look = target.getRotationVec(1.0f);
                return new Vec3d(
                        target.getX() - look.x * 1.5,
                        target.getY(),
                        target.getZ() - look.z * 1.5);
            }
            // No target — short forward dash
            Vec3d dir = player.getRotationVec(1.0f);
            return player.getPos().add(dir.multiply(3.0));
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
