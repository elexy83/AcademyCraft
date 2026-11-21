package cn.academy.ability.vanilla.teleporter.util;

import cn.academy.ability.vanilla.util.HandlerLifePeroidEvent;
import cn.lambdalib2.event.MinecraftForge;
import net.minecraft.entity.player.PlayerEntity;

/**
 * @author WeAthFolD
 */
public class GravityCancellor extends HandlerLifePeroidEvent
{
    private final PlayerEntity p;

    public GravityCancellor(PlayerEntity _p, int _ticks) {
        super(_ticks);
        p = _p;
    }

    public final boolean isDead() {
        return tick >= maxTick;
    }

    public final void setDead() {
        this.tick = maxTick;
    }

    public final void reset() {
        this.tick = 0;
    }

    @Override
    public boolean onTick() {
        if (!p.getAbilities().flying) {
            if (!p.isOnGround()) {
                p.setVelocity(p.getVelocity().add(0, 0.072, 0));
            }
        }
        return true;
    }

    @Override
    public void onDeath(){
        MinecraftForge.EVENT_BUS.unregister(this);
    }
}
