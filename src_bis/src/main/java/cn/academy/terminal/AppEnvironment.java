package cn.academy.terminal;

import cn.academy.client.auxgui.TerminalUI;
import cn.lambdalib2.util.Side;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

/**
 * @author WeAthFolD
 */
public class AppEnvironment {

    /*
     * Instances to be injected when startup
     */
    public App app;
    public TerminalUI terminal;

    /**
     * Called just before environment is activated on client side. Load the
     * data.
     */
    public void onStart() {
    }

    protected App getApp() {
        return app;
    }

    protected TerminalUI getTerminal() {
        return terminal;
    }

    protected PlayerEntity getPlayer() {
        return MinecraftClient.getInstance().player;
    }

}