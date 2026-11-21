package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.ctrl.KeyDelegates;
import cn.lambdalib2.event.MinecraftForge;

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

}
