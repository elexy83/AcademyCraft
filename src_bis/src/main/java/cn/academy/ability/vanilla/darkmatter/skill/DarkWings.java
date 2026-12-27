package cn.academy.ability.vanilla.darkmatter.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DMSounds;
import cn.academy.ability.vanilla.darkmatter.DarkMatterData;
import cn.academy.ability.vanilla.darkmatter.DarkMatterHelper;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Dark Wings (Dark Matter, level 1): deploys or folds two white wings of unknown matter. While they are out the
 * player can double jump (fly with Skyward Wings) and slowly loses CP; every other skill needs them.
 */
public class DarkWings extends Skill {

    public static final DarkWings INSTANCE = new DarkWings();

    private DarkWings() {
        super("dark_wings", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends DMContext.Press<DarkWings> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected void perform() {
            DarkMatterData data = data();
            if (data.wings) {
                data.setWings(false);
                DarkMatterHelper.play(player, DMSounds.FLAP, 0.8f, 0.7f);
                ctx.setCooldown(10);
                return;
            }
            if (!consume(lerp(30, 20), lerp(120, 80))) {
                return;
            }
            data.updateShape(ctx.getSkillExp());
            data.setWings(true);
            DMEffects.wingAction(player, DMEffects.ACTION_DEPLOY);
            DarkMatterHelper.play(player, DMSounds.WINGS, 1.0f, 1.0f);
            DarkMatterHelper.play(player, DMSounds.CHIME, 0.6f, 1.5f);
            ctx.addSkillExp(0.006f);
            ctx.setCooldown(10);
        }

    }

}
