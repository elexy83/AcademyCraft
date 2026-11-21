package cn.lambdalib2.event.forge;

import cn.lambdalib2.event.Cancelable;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;

/**
 * Port of Forge's LivingAttackEvent: fired at the very beginning of LivingEntity#damage. Canceling it makes the
 * attack fail.
 */
@Cancelable
public class LivingAttackEvent extends LivingEvent {
    private final DamageSource source;
    private final float amount;

    public LivingAttackEvent(LivingEntity entity, DamageSource source, float amount) {
        super(entity);
        this.source = source;
        this.amount = amount;
    }

    public DamageSource getSource() {
        return source;
    }

    public float getAmount() {
        return amount;
    }
}
