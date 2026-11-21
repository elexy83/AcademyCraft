package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Body Intensify
 * @author WeAthFolD, KSkun
 */
public class BodyIntensify extends Skill {

    public static final int MIN_TIME = 10;
    public static final int MAX_TIME = 40;
    public static final int MAX_TOLERANT_TIME = 100;
    public static final String LOOP_SOUND = "em.intensify_loop";
    public static final String ACTIVATE_SOUND = "em.intensify_activate";

    public static final List<StatusEffectInstance> effects = Collections.unmodifiableList(Arrays.asList(
        new StatusEffectInstance(StatusEffects.SPEED, 0, 3),
        new StatusEffectInstance(StatusEffects.JUMP_BOOST, 0, 1),
        new StatusEffectInstance(StatusEffects.REGENERATION, 0, 1),
        new StatusEffectInstance(StatusEffects.STRENGTH, 0, 1),
        new StatusEffectInstance(StatusEffects.RESISTANCE, 0, 1)
    ));

    public static final BodyIntensify INSTANCE = new BodyIntensify();

    private BodyIntensify() {
        super("body_intensify", 3);
    }

    public static StatusEffectInstance createEffect(StatusEffectInstance effect, int level, int duration) {
        return new StatusEffectInstance(effect.getEffectType(), duration, Math.min(level, effect.getAmplifier()),
            effect.isAmbient(), true);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new IntensifyContext(p));
    }

}
