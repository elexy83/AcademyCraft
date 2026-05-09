package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Penetrate Teleport — Teleporter level 2.
 * Teleport through a wall: steps forward, passes through blocks, exits the other side.
 *
 * Port of PenetrateTeleport.java (Forge 1.12.2).
 * Simplified: mouse-wheel distance adjustment and EntityTPMarking not yet ported.
 *
 * getDest algorithm (3-stage):
 *   Stage 0: in open air — advance until first solid block.
 *   Stage 1: inside solid — advance until open air.
 *   Stage 2: in open air after wall — stop after 4 extra open steps or first new block.
 *
 * Parameters:
 *   maxDist     = lerp(10, 35, exp)
 *   overload    = lerp(80, 50, exp)
 *   cpPerBlock  = lerp(14, 9, exp)
 *   expIncr     = 0.00014 * distance
 *   cooldown    = lerp(50, 30, exp)
 */
public class PenetrateTeleport extends Skill {

    public static final PenetrateTeleport INSTANCE = new PenetrateTeleport();

    private PenetrateTeleport() { super("penetrate_tp", 2); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new PTContext(p, this));
    }

    public static class PTContext extends Context<PenetrateTeleport> {

        private static final String MSG_EXECUTE = "execute";

        public PTContext(PlayerEntity p, PenetrateTeleport s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYUP,    args -> { if (isRemote())  sendToServer(MSG_EXECUTE); });
            listen(MSG_KEYABORT, args -> { if (isRemote())  terminate(); });
            listen(MSG_EXECUTE,  args -> { if (!isRemote()) s_execute(); });
        }

        private void s_execute() {
            float exp      = AbilityData.get(player).getSkillExp(skill);
            float maxDist  = lerp(10, 35, exp);
            Dest  dest     = getDest(exp, maxDist);

            if (!dest.available) { terminate(); return; }

            double distance = player.getPos().distanceTo(dest.pos);
            float  overload    = lerp(80, 50, exp);
            float  cpPerBlock  = lerp(14, 9, exp);
            CPData.get(player).performWithForce(player, overload, (float)(distance * cpPerBlock));

            if (player.hasVehicle()) player.stopRiding();
            player.teleport(dest.pos.x, dest.pos.y, dest.pos.z, false);
            player.fallDistance = 0;

            AbilityData.get(player).addSkillExp(player, skill, (float)(0.00014f * distance));
            CooldownData.of(player).set(skill, (int) lerp(50, 30, exp));
            terminate();
        }

        /**
         * Walk forward in 0.8-block steps. Transition through 3 stages:
         * 0 = open (before wall), 1 = inside wall, 2 = open (after wall).
         * Returns the position we reach when stage 2 ends (or fails).
         */
        private Dest getDest(float exp, float maxDist) {
            CPData cpData  = CPData.get(player);
            float  cpPer   = lerp(14, 9, exp);
            double cplim   = cpData.getCP() / cpPer;
            double dist    = Math.min(maxDist, cplim);

            final double STEP = 0.8;
            double x   = player.getX();
            double y   = player.getY();
            double z   = player.getZ();
            Vec3d  dir = player.getRotationVec(1.0f).normalize();

            int stage = 0, counter = 0;
            double walked = 0;
            while (walked <= dist) {
                boolean open = hasPlace(x, y, z);
                if (stage == 0) {
                    if (!open) stage = 1;
                } else if (stage == 1) {
                    if (open) stage = 2;
                } else {
                    counter++;
                    if (!open || counter > 4) break;
                }
                walked += STEP;
                x += STEP * dir.x;
                y += STEP * dir.y;
                z += STEP * dir.z;
            }
            return new Dest(new Vec3d(x, y, z), stage != 1);
        }

        /** True if the 2-block column at (x,y,z) is passable. */
        private boolean hasPlace(double x, double y, double z) {
            BlockState s1 = player.getWorld().getBlockState(new BlockPos((int) x, (int) y,     (int) z));
            BlockState s2 = player.getWorld().getBlockState(new BlockPos((int) x, (int) y + 1, (int) z));
            return !s1.isSolidBlock(player.getWorld(), new BlockPos((int) x, (int) y,     (int) z))
                && !s2.isSolidBlock(player.getWorld(), new BlockPos((int) x, (int) y + 1, (int) z));
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }

    public static class Dest {
        public final Vec3d pos;
        public final boolean available;
        public Dest(Vec3d pos, boolean available) { this.pos = pos; this.available = available; }
    }
}
