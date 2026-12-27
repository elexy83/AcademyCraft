package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.liquidshadow.item.LiquidItems;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Liquid Pick (Liquid Shadow, level 1): like Liquid Blade with a pickaxe (iron, diamond from 40 %, netherite from
 * 70 %, faster with the experience).
 */
public class LiquidPick extends Skill {

    public static final LiquidPick INSTANCE = new LiquidPick();

    private LiquidPick() {
        super("liquid_pick", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends LSContext.Press<LiquidPick> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            return LiquidBlade.makeOrMelt(this, LiquidItems.LIQUID_PICKAXE, LiquidItems::pickaxe, Enchantments.FORTUNE, 3);
        }

    }

}
