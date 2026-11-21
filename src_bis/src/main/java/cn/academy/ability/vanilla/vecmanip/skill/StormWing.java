package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.ContextManager;
import cn.academy.ability.context.DelegateState;
import cn.academy.ability.context.KeyDelegate;
import net.minecraft.util.Identifier;

/**
 * object StormWing of StormWing.scala.
 */
public class StormWing extends Skill {

    public static final StormWing INSTANCE = new StormWing();

    private StormWing() {
        super("storm_wing", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        rt.addKey(keyid, new KeyDelegate() {
            @Override
            public void onKeyDown() {
                StormWingContext ctx = currentContext();
                if (ctx != null) {
                    ctx.terminate();
                } else {
                    StormWingContext created = new StormWingContext(rt.getEntity());
                    ContextManager.instance.activate(created);
                }
            }

            @Override
            public DelegateState getState() {
                StormWingContext ctx = currentContext();
                if (ctx != null) {
                    return ctx.getState() == StormWingContext.STATE_ACTIVE ? DelegateState.ACTIVE : DelegateState.CHARGE;
                }
                return DelegateState.IDLE;
            }

            private StormWingContext currentContext() {
                return ContextManager.instance.findLocal(StormWingContext.class).orElse(null);
            }

            @Override
            public Identifier getIcon() {
                return StormWing.INSTANCE.getHintIcon();
            }

            @Override
            public int createID() {
                return 0;
            }

            @Override
            public Skill getSkill() {
                return StormWing.INSTANCE;
            }
        });
    }

}
