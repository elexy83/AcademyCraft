package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Flashing — Teleporter level 5.
 * Instant long-range teleport in look direction (up to 80 blocks).
 * No line-of-sight requirement — teleports to the furthest safe position.
 * CP: lerp(200, 130, exp). Overload: lerp(100, 60, exp). Cooldown: lerp(80, 40, exp).
 *
 * Port of Flashing.java (Forge 1.12.2).
 */
public class Flashing extends Skill {

    public static final Flashing INSTANCE = new Flashing();

    private Flashing() { super("flashing", 5); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new FlashContext(p, this));
    }

    public static class FlashContext extends Context<Flashing> {

        static final String MSG_PERFORM = "perform";

        public FlashContext(PlayerEntity p, Flashing s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYDOWN, args -> { if (isRemote()) sendToServer(MSG_PERFORM); });
            listen(MSG_PERFORM, args -> { if (!isRemote()) s_perform(); });
        }

        private void s_perform() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float range    = lerp(40, 80, exp);
            float overload = lerp(100, 60, exp);
            float cp       = lerp(200, 130, exp);

            if (!CPData.get(player).perform(overload, cp)) { terminate(); return; }

            Vec3d start = player.getEyePos();
            Vec3d dir   = player.getRotationVec(1.0f);
            Vec3d end   = start.add(dir.multiply(range));

            // Find furthest clear spot along ray
            BlockHitResult hit = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));

            Vec3d dest;
            if (hit.getType() != HitResult.Type.MISS) {
                // Step back slightly from block surface
                dest = hit.getPos().subtract(dir.multiply(0.5));
            } else {
                dest = end;
            }

            player.teleport(dest.x, dest.y, dest.z, false);
            player.fallDistance = 0;

            AbilityData.get(player).addSkillExp(player, skill, 0.003f);
            CooldownData.of(player).set(skill, (int) lerp(80, 40, exp));
            sendToClient(MSG_PERFORM);
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
