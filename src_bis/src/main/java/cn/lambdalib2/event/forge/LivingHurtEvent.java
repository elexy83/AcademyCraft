package cn.lambdalib2.event.forge;

import cn.lambdalib2.event.Cancelable;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;

/**
 * Port of Forge's LivingHurtEvent: fired (server side) before armor is applied to the damage.
 * Canceling it or setting the amount to 0 prevents the damage.
 */
@Cancelable
public class LivingHurtEvent extends LivingEvent {
    private final DamageSource source;
    private float amount;

    public LivingHurtEvent(LivingEntity entity, DamageSource source, float amount) {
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

    public void setAmount(float amount) {
        this.amount = amount;
    }
}
