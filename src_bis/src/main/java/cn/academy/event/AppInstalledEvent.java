package cn.academy.event;

import cn.academy.terminal.App;
import cn.lambdalib2.event.Event;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Fired in both client and server when any app is installed, disregarding pre-installed apps.
 * @author WeAthFolD
 */
public class AppInstalledEvent extends Event {
    
    public final PlayerEntity player;
    public final App app;
    
    public AppInstalledEvent(PlayerEntity _player, App _app) {
        player = _player;
        app = _app;
    }
    
}