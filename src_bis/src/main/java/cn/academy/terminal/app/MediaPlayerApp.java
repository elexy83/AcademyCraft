package cn.academy.terminal.app;

import cn.academy.terminal.App;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;

public class MediaPlayerApp extends App {

    public static final MediaPlayerApp INSTANCE = new MediaPlayerApp();

    public MediaPlayerApp() {
        super("media_player");
    }

    @Environment(EnvType.CLIENT)
    @Override
    public Screen createScreen(Screen parentTerminalScreen) {
        return parentTerminalScreen;
    }
}
