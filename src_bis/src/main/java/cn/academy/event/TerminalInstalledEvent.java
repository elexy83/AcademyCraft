package cn.academy.event;

import cn.lambdalib2.event.Event;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Fired both at client and server when player installed data terminal.
 * @author WeAthFolD
 */
public class TerminalInstalledEvent extends Event {
    
    final PlayerEntity player;
    
    public TerminalInstalledEvent(PlayerEntity _player) {
        player = _player;
    }
    
}