package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.ContextManager;
import cn.academy.ability.ctrl.KeyDelegates;
import cn.lambdalib2.event.MinecraftForge;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * object VecReflection of VecReflection.scala.
 */
public class VecReflection extends Skill {

    public static final VecReflection INSTANCE = new VecReflection();

    private VecReflection() {
        super("vec_reflection", 4);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        rt.addKey(keyid, KeyDelegates.contextActivate(this, VecReflectionContext.class, VecReflectionContext::new));
    }

    /**
     * Port addition: whether the entity is a player whose Vector Reflection is on. Its reflection absorbs the attacks
     * (VecReflectionContext), so what comes with them (a push, a slowness, fire) must not touch him either. Works on
     * both sides (a client knows the reflections of the players around it).
     */
    public static boolean reflects(Entity e) {
        return e instanceof PlayerEntity p && ContextManager.instance.find(VecReflectionContext.class, p).isPresent();
    }

}
