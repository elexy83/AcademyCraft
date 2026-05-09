package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CooldownData;
import cn.academy.entity.EntityMdBall;
import cn.academy.entity.ACEntities;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Electron Bomb — Meltdowner level 1.
 * Spawns an orbiting meltdowner ball; when the ball's life expires it fires a ray
 * toward the player's look destination and attacks any entity in the path.
 *
 * Port of ElectronBomb.java (Forge 1.12.2).
 */
public class ElectronBomb extends Skill {

    public static final ElectronBomb INSTANCE = new ElectronBomb();

    private ElectronBomb() { super("electron_bomb", 1); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new EBContext(p, this));
    }

    public static class EBContext extends Context<ElectronBomb> {

        private static final String MSG_FIRE = "fire";
        private static final int    LIFE          = 20;
        private static final int    LIFE_IMPROVED = 5;   // shorter fuse at high exp
        private static final double DEST_RANGE    = 15.0;

        private EntityMdBall ball  = null;
        private int          ticks = 0;
        private float        exp   = 0f;

        public EBContext(PlayerEntity p, ElectronBomb s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE, args -> { if (!isRemote()) s_execute(); });
            listen(MSG_TICK,      args -> { if (!isRemote()) s_tick();    });
            listen(MSG_FIRE,      args -> { if (!isRemote()) s_fire();    });
        }

        private void s_execute() {
            exp = AbilityData.get(player).getSkillExp(skill);
            ball = new EntityMdBall(ACEntities.MD_BALL, player);
            player.getWorld().spawnEntity(ball);

            AbilityData.get(player).addSkillExp(player, skill, 0.005f);
            CooldownData.of(player).set(skill, (int) lerp(20, 10, exp));
            // Fire will happen when ball expires
        }

        private void s_tick() {
            if (ball == null) return;
            ticks++;
            int life = exp > 0.8f ? LIFE_IMPROVED : LIFE;
            if (ticks >= life || ball.isRemoved()) {
                sendToSelf(MSG_FIRE);
            }
        }

        private void s_fire() {
            if (ball != null && !ball.isRemoved()) {
                Vec3d ballEye = ball.getEyePos();
                Vec3d dest    = getLookDest();
                attackAlongRay(ballEye, dest);
                ball.discard();
            }
            terminate();
        }

        /** Destination 15 blocks in player's look direction (block surface or end). */
        private Vec3d getLookDest() {
            Vec3d start = player.getEyePos();
            Vec3d end   = start.add(player.getRotationVec(1.0f).multiply(DEST_RANGE));
            BlockHitResult hit = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            return hit.getType() != HitResult.Type.MISS ? hit.getPos() : end;
        }

        private void attackAlongRay(Vec3d from, Vec3d to) {
            Box box = new Box(
                Math.min(from.x, to.x) - 1, Math.min(from.y, to.y) - 1, Math.min(from.z, to.z) - 1,
                Math.max(from.x, to.x) + 1, Math.max(from.y, to.y) + 1, Math.max(from.z, to.z) + 1
            );
            List<Entity> candidates = player.getWorld().getOtherEntities(player, box,
                e -> e.isAlive() && !(e instanceof EntityMdBall));
            float damage = lerp(6, 12, exp);
            AbilityContext ctx = AbilityContext.of(player, skill);
            for (Entity target : candidates) {
                Vec3d hit = target.getBoundingBox().expand(0.3).raycast(from, to).orElse(null);
                if (hit != null) {
                    ctx.attack(target, damage);
                    break;
                }
            }
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
