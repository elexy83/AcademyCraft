package cn.lambdalib2.event.forge;

import cn.lambdalib2.event.Cancelable;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;

/** Port of Forge's LivingDeathEvent (fired at the beginning of LivingEntity#onDeath). */
@Cancelable
public class LivingDeathEvent extends LivingEvent {
    private final DamageSource source;

    public LivingDeathEvent(LivingEntity entity, DamageSource source) {
        super(entity);
        this.source = source;
    }

    public DamageSource getSource() {
        return source;
    }
}
