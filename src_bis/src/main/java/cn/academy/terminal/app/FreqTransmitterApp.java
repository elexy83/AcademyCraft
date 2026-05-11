package cn.academy.terminal.app;

import cn.academy.terminal.App;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;

public class FreqTransmitterApp extends App {

    public static final FreqTransmitterApp INSTANCE = new FreqTransmitterApp();

    public FreqTransmitterApp() {
        super("freq_transmitter");
    }

    @Environment(EnvType.CLIENT)
    @Override
    public Screen createScreen(Screen parentTerminalScreen) {
        return parentTerminalScreen;
    }
}
