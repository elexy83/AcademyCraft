package cn.academy.event;

import cn.academy.entity.EntityCoinThrowing;
import cn.lambdalib2.event.forge.PlayerEvent;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Fired when a player throws a coin (on both sides).
 */
public class CoinThrowEvent extends PlayerEvent {

    public final EntityCoinThrowing coin;

    public CoinThrowEvent(PlayerEntity _player, EntityCoinThrowing _coin) {
        super(_player);
        coin = _coin;
    }

}
