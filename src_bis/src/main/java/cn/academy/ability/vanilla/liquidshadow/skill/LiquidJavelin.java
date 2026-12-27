package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidJavelin;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Liquid Javelin (Liquid Shadow, level 2): hold to raise a javelin of liquid metal, release to throw it like a trident.
 * It takes a capsule, given back when the player comes near the javelin lying where it fell.
 */
public class LiquidJavelin extends Skill {

    public static final LiquidJavelin INSTANCE = new LiquidJavelin();

    private LiquidJavelin() {
        super("liquid_javelin", 2);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends LSContext.Charge<LiquidJavelin> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean start() {
            if (!LSHelper.has(player, 1)) {
                return false;
            }
            data().setJavelin(true);
            LSHelper.play(player, LSSounds.FORM, 1.0f, 1.0f);
            return true;
        }

        @Override
        protected void release() {
            if (ticks < 8 || !LSHelper.has(player, 1) || !consume(lerp(18, 12), lerp(80, 55))) {
                return;
            }
            LSHelper.take(player, 1);
            player.getWorld().spawnEntity(new EntityLiquidJavelin(player.getWorld(), player, lerp(8, 18),
                    LSHelper.alloyLevel(player, 2)));
            LSHelper.play(player, LSSounds.THROW, 1.0f, 1.0f);
            ctx.setCooldown((int) lerp(30, 15));
            ctx.addSkillExp(0.005f);
            alloyExp();
        }

        @Override
        protected void end() {
            data().setJavelin(false);
        }

    }

}
