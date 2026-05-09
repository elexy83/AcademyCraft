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
 * Location Teleport — Teleporter level 3.
 * Teleports the player to the block surface they are looking at (up to 30 blocks).
 * CP: lerp(100, 60, exp). Overload: lerp(50, 30, exp). Cooldown: lerp(40, 20, exp).
 *
 * Port of LocationTeleport.scala (Forge 1.12.2).
 */
public class LocationTeleport extends Skill {

    public static final LocationTeleport INSTANCE = new LocationTeleport();

    private LocationTeleport() { super("location_tp", 3); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new LTContext(p, this));
    }

    public static class LTContext extends Context<LocationTeleport> {

        static final String MSG_PERFORM = "perform";

        public LTContext(PlayerEntity p, LocationTeleport s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYDOWN, args -> { if (isRemote()) sendToServer(MSG_PERFORM); });
            listen(MSG_PERFORM, args -> { if (!isRemote()) s_perform(); });
        }

        private void s_perform() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float range    = lerp(10, 30, exp);
            float overload = lerp(50, 30, exp);
            float cp       = lerp(100, 60, exp);

            if (!CPData.get(player).perform(overload, cp)) { terminate(); return; }

            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).multiply(range));

            BlockHitResult hit = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));

            if (hit.getType() != HitResult.Type.MISS) {
                BlockPos bp = hit.getBlockPos().offset(hit.getSide());
                player.teleport(bp.getX() + 0.5, bp.getY(), bp.getZ() + 0.5, false);
                player.fallDistance = 0;
                AbilityData.get(player).addSkillExp(player, skill, 0.004f);
            }

            CooldownData.of(player).set(skill, (int) lerp(40, 20, exp));
            sendToClient(MSG_PERFORM);
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
