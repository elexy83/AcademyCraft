package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.liquidshadow.LSEffects;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone;
import cn.academy.entity.ACEntities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.Vec3d;

/**
 * Shadow Clone (Liquid Shadow, level 4): 4 capsules become a clone of liquid metal that follows the player like a tamed
 * wolf and fights his enemies, its arm turned liquid: the whip, the hammer once the skill is at 30 %, the javelin at
 * 60 % (EntityLiquidClone). Up to 1 + 9 x % clones. A clone lives until it is killed; its liquid is lost then.
 */
public class ShadowClone extends Skill {

    public static final ShadowClone INSTANCE = new ShadowClone();

    private ShadowClone() {
        super("shadow_clone", 4);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    /** The clones of the player in his world. */
    public static int clones(PlayerEntity player) {
        if (!(player.getWorld() instanceof ServerWorld world)) {
            return 0;
        }
        return world.getEntitiesByType(TypeFilter.instanceOf(EntityLiquidClone.class),
                c -> c.isAlive() && player.getUuid().equals(c.getOwnerUuid())).size();
    }

    public static class Ctx extends LSContext.Press<ShadowClone> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            int max = 1 + (int) (9 * exp() + 1e-4f);
            if (clones(player) >= max) {
                LSHelper.fail(player, "clones_max", max);
                return false;
            }
            if (!LSHelper.has(player, 4) || !consume(lerp(40, 28), lerp(200, 140))) {
                return false;
            }
            LSHelper.take(player, 4);
            EntityLiquidClone clone = ACEntities.LIQUID_CLONE.create(player.getWorld());
            if (clone == null) {
                return false;
            }
            Vec3d look = player.getRotationVec(1);
            Vec3d side = new Vec3d(-look.z, 0, look.x);
            side = side.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : side.normalize();
            Vec3d at = player.getPos().add(side.multiply(1.2));
            clone.refreshPositionAndAngles(at.x, player.getY(), at.z, player.getYaw(), 0);
            clone.setCreator(player, lerp(4, 8), LSHelper.alloyLevel(player, 5), exp());
            player.getWorld().spawnEntity(clone);
            LSEffects.splash(player, at.add(0, 1, 0), 1.2f);
            LSHelper.play(player, LSSounds.SLIP, 1.0f, 1.0f);
            ctx.setCooldown(20);
            ctx.addSkillExp(0.01f);
            alloyExp();
            return false;
        }

    }

}
