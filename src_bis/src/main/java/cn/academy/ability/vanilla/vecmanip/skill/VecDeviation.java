package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.ContextManager;
import cn.academy.ability.ctrl.KeyDelegates;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.LivingHurtEvent;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Optional;

/**
 * object VecDeviation of VecDeviation.scala.
 * <p>
 * Kept from the original: onLivingHurt uses the first alive VecDeviation context it finds, whichever player was hurt.
 */
public class VecDeviation extends Skill {

    public static final VecDeviation INSTANCE = new VecDeviation();

    private VecDeviation() {
        super("vec_deviation", 2);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        rt.addKey(keyid, KeyDelegates.contextActivate(this, VecDeviationContext.class, VecDeviationContext::new));
    }

    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent evt) {
        // Port addition: Dark Matter's Unknown Matter goes through the deviation
        if (cn.academy.ability.vanilla.darkmatter.DarkMatterHelper.pierces(evt.getSource())) {
            return;
        }
        if (evt.getEntity() instanceof PlayerEntity hurt) {
            // Port fix: the original took the first deviation found, any player's: in multiplayer, the deviation of
            // one player protected all the others (and cost him the CP)
            Optional<VecDeviationContext> ctx = ContextManager.instance.find(VecDeviationContext.class, hurt);
            if (ctx.isPresent() && evt.getAmount() <= 9999) {
                float reduce = ctx.get().reduceDamage(evt.getAmount());
                evt.setAmount(reduce);
            }
        }
    }

}
