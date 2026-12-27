package cn.academy.ability.vanilla.liquidshadow.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LSSounds;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidDisc;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Ricochet Disc (Liquid Shadow, level 3): a disc of liquid metal flies straight ahead; hitting a target, it ricochets
 * to the nearest other one; it stops on a block, where it can be recovered (its capsule comes back).
 */
public class RicochetDisc extends Skill {

    public static final RicochetDisc INSTANCE = new RicochetDisc();

    private RicochetDisc() {
        super("ricochet_disc", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends LSContext.Press<RicochetDisc> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            if (!LSHelper.has(player, 1) || !consume(lerp(14, 9), lerp(70, 45))) {
                return false;
            }
            LSHelper.take(player, 1);
            player.getWorld().spawnEntity(new EntityLiquidDisc(player.getWorld(), player, lerp(6, 12),
                    Math.round(lerp(2, 6)), LSHelper.alloyLevel(player, 2)));
            LSHelper.play(player, LSSounds.THROW, 1.0f, 1.0f);
            ctx.setCooldown((int) lerp(30, 15));
            ctx.addSkillExp(0.005f);
            alloyExp();
            return false;
        }

    }

}
