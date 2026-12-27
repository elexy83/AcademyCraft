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
 * Wing Strike (Dark Matter, level 1): the wings sweep in front of the player and hit what they meet.
 */
public class WingStrike extends Skill {

    public static final WingStrike INSTANCE = new WingStrike();

    /** The blade meets what is in front at the end of its cut, 0.14 s after the cast (POWER_DESIGN.md § 10.7). */
    static final int HIT_TICKS = 3;

    private WingStrike() {
        super("wing_strike", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends DMContext.Press<WingStrike> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            if (!DarkMatterHelper.checkWings(player) || !consume(lerp(15, 10), lerp(70, 45))) {
                return;
            }
            float damage = lerp(6, 11);
            DMEffects.wingAction(player, DMEffects.ACTION_STRIKE);
            DarkMatterHelper.play(player, DMSounds.SWEEP, 1.0f, 1.3f);
            DarkMatterHelper.play(player, DMSounds.CUT, 0.9f, 1.4f);
            ctx.setCooldown((int) lerp(20, 8));
            later(HIT_TICKS, () -> {
                List<LivingEntity> hit = DarkMatterHelper.inCone(player, 4.5, 45);
                Vec3d look = player.getRotationVec(1);
                for (LivingEntity e : hit) {
                    if (DarkMatterHelper.attack(ctx, e, damage)) {   // a Vector Reflection: not pushed either
                        DarkMatterHelper.push(e, look, 0.7, 0.25);
                    }
                    DMEffects.cut(player, e);
                }
                if (!hit.isEmpty()) {
                    ctx.addSkillExp(0.006f);
                }
            });
        }

    }

}
