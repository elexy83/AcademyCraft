package cn.academy.event.ability;

import cn.academy.ability.Skill;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Port of the original CalcEvent system.
 * Allows modifying calculation results (e.g., CP/Overload limits, damage) via callbacks.
 */
public class CalcEvent<T> {

    public T value;

    public CalcEvent(T initial) {
        this.value = initial;
    }

    public static class PlayerCalcEvent<T> extends CalcEvent<T> {
        public final PlayerEntity player;

        public PlayerCalcEvent(PlayerEntity player, T initial) {
            super(initial);
            this.player = player;
        }
    }

    // --- Specific Event Definitions ---

    public static final Event<MaxCPCallback> MAX_CP = EventFactory.createArrayBacked(MaxCPCallback.class,
            callbacks -> event -> { for (MaxCPCallback c : callbacks) c.onCalc(event); });

    public interface MaxCPCallback { void onCalc(MaxCP event); }

    public static class MaxCP extends PlayerCalcEvent<Float> {
        public MaxCP(PlayerEntity player, float initial) { super(player, initial); }
        public float calc() { MAX_CP.invoker().onCalc(this); return value; }
    }


    public static final Event<CPRecoverSpeedCallback> CP_RECOVER_SPEED = EventFactory.createArrayBacked(CPRecoverSpeedCallback.class,
            callbacks -> event -> { for (CPRecoverSpeedCallback c : callbacks) c.onCalc(event); });

    public interface CPRecoverSpeedCallback { void onCalc(CPRecoverSpeed event); }

    public static class CPRecoverSpeed extends PlayerCalcEvent<Float> {
        public CPRecoverSpeed(PlayerEntity player, float initial) { super(player, initial); }
        public float calc() { CP_RECOVER_SPEED.invoker().onCalc(this); return value; }
    }


    public static final Event<OverloadRecoverSpeedCallback> OVERLOAD_RECOVER_SPEED = EventFactory.createArrayBacked(OverloadRecoverSpeedCallback.class,
            callbacks -> event -> { for (OverloadRecoverSpeedCallback c : callbacks) c.onCalc(event); });

    public interface OverloadRecoverSpeedCallback { void onCalc(OverloadRecoverSpeed event); }

    public static class OverloadRecoverSpeed extends PlayerCalcEvent<Float> {
        public OverloadRecoverSpeed(PlayerEntity player, float initial) { super(player, initial); }
        public float calc() { OVERLOAD_RECOVER_SPEED.invoker().onCalc(this); return value; }
    }


    public static final Event<MaxOverloadCallback> MAX_OVERLOAD = EventFactory.createArrayBacked(MaxOverloadCallback.class,
            callbacks -> event -> { for (MaxOverloadCallback c : callbacks) c.onCalc(event); });

    public interface MaxOverloadCallback { void onCalc(MaxOverload event); }

    public static class MaxOverload extends PlayerCalcEvent<Float> {
        public MaxOverload(PlayerEntity player, float initial) { super(player, initial); }
        public float calc() { MAX_OVERLOAD.invoker().onCalc(this); return value; }
    }


    public static final Event<SkillAttackCallback> SKILL_ATTACK = EventFactory.createArrayBacked(SkillAttackCallback.class,
            callbacks -> event -> { for (SkillAttackCallback c : callbacks) c.onCalc(event); });

    public interface SkillAttackCallback { void onCalc(SkillAttack event); }

    public static class SkillAttack extends PlayerCalcEvent<Float> {
        public final Skill skill;
        public final Entity target;

        public SkillAttack(PlayerEntity player, Skill skill, Entity target, float initial) {
            super(player, initial);
            this.skill = skill;
            this.target = target;
        }
        public float calc() { SKILL_ATTACK.invoker().onCalc(this); return value; }
    }
}
