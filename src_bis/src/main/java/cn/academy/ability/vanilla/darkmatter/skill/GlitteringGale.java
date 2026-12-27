package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.darkmatter.DarkMatterHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Glittering Gale (Dark Matter, level 2): a beat of the wings throws a gust of wind glittering in white in front of
 * the player, which blows the entities away.
 */
public class GlitteringGale extends Skill {

    public static final GlitteringGale INSTANCE = new GlitteringGale();

    private GlitteringGale() {
        super("glittering_gale", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends DMContext.Press<GlitteringGale> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            if (!DarkMatterHelper.checkWings(player) || !consume(lerp(25, 15), lerp(120, 80))) {
                return;
            }
            float range = lerp(8, 14), damage = lerp(4, 8), strength = lerp(1.5f, 2.5f);
            Vec3d look = player.getRotationVec(1);
            for (LivingEntity e : DarkMatterHelper.inCone(player, range, 35)) {
                double d = e.distanceTo(player);
                double f = 1 - Math.min(1, d / range) * 0.6;
                // when the front of the gust gets to it (POWER_DESIGN.md § 10.7): it leaves 0.75 blocks ahead 0.17 s
                // after the cast, at 28 blocks a second
                later((int) Math.round(20 * (0.17 + Math.max(0, d - 1.1) / 28)), () -> {
                    if (!e.isAlive()) {
                        return;
                    }
                    if (DarkMatterHelper.attack(ctx, e, damage)) {   // a Vector Reflection: not pushed either
                        DarkMatterHelper.push(e, look, strength * f, 0.4 * f);
                    }
                    ctx.addSkillExp(0.004f);
                });
            }
            DMEffects.wingAction(player, DMEffects.ACTION_GALE);
            DMEffects.gale(player, range);
            DarkMatterHelper.play(player, DMSounds.GUST, 1.2f, 1.0f);
            DarkMatterHelper.play(player, DMSounds.CHIME, 0.7f, 1.8f);
            ctx.setCooldown((int) lerp(60, 30));
        }

    }

}
