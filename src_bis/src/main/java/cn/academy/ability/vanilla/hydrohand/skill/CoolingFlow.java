package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.datapart.AbilityData;
import cn.academy.event.ability.CalcEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.util.MathUtils;

/**
 * Cooling Flow (Hydro Hand, level 4, passive): the serpents cool the player down, so every available serpent lowers
 * the CP costs by 2 % to 6 % (up to 36 % with 6 serpents). Progresses while serpents are available (HydroData).
 */
public class CoolingFlow extends Skill {

    public static final CoolingFlow INSTANCE = new CoolingFlow();

    private CoolingFlow() {
        super("cooling_flow", 4);
        canControl = false;
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** The CP cost factor for the player (1: no reduction). */
    public float costFactor(AbilityData aData, HydroData data) {
        if (!aData.isSkillLearned(this)) {
            return 1;
        }
        float perSerpent = MathUtils.lerpf(0.02f, 0.06f, aData.getSkillExp(this));
        return Math.max(0, 1 - perSerpent * data.available());
    }

    @SubscribeEvent
    public void onPerform(CalcEvent.SkillPerform event) {
        if (event.cp > 0) {
            event.cp *= costFactor(AbilityData.get(event.player), HydroData.get(event.player));
        }
    }

}
