package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.darkmatter.DarkMatterHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Wing Lance (Dark Matter, level 2): both main wings stretch forward and become the line that strikes far: every
 * entity on it, up to the first block.
 */
public class WingLance extends Skill {

    public static final WingLance INSTANCE = new WingLance();

    private WingLance() {
        super("wing_lance", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends DMContext.Press<WingLance> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            if (!DarkMatterHelper.checkWings(player) || !consume(lerp(22, 14), lerp(110, 75))) {
                return;
            }
            float range = lerp(13, 23);
            Vec3d look = player.getRotationVec(1), eyes = player.getEyePos();
            List<LivingEntity> hit = DarkMatterHelper.onLine(player, range, 0.9);
            float damage = lerp(8, 15);
            double dist = DarkMatterHelper.blockDistance(player, range);
            for (LivingEntity e : hit) {
                // where the lance goes through it, when its point gets there (it grows in 0.12 s: POWER_DESIGN.md § 10.7)
                double along = Math.max(0, Math.min(dist, e.getBoundingBox().getCenter().subtract(eyes).dotProduct(look)));
                Vec3d at = eyes.add(look.multiply(along));
                later((int) Math.round(2.4 * along / Math.max(1, dist)), () -> {
                    if (!e.isAlive()) {
                        return;
                    }
                    if (DarkMatterHelper.attack(ctx, e, damage)) {   // a Vector Reflection: not pushed either
                        DarkMatterHelper.push(e, look, 0.5, 0.15);
                    }
                    ctx.addSkillExp(0.004f);
                    DMEffects.lanceHit(player, at);
                });
            }
            Vec3d end = eyes.add(look.multiply(dist));
            DMEffects.wingAction(player, DMEffects.ACTION_LANCE);
            DMEffects.lance(player, end);
            DarkMatterHelper.play(player, DMSounds.LANCE, 1.0f, 0.7f);
            DarkMatterHelper.play(player, DMSounds.FLAP, 0.9f, 0.6f);
            ctx.setCooldown((int) lerp(40, 20));
        }

    }

}
