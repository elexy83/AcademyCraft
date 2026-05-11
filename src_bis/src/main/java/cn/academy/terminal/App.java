package cn.academy.terminal;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Represents an Application in the Data Terminal.
 */
public abstract class App {

    int appid;
    private final String name;
    protected Identifier icon;

    private boolean preInstalled = false;

    public App(String name) {
        this.name = name;
        this.icon = Identifier.of("academy", "textures/guis/apps/" + name + "/icon.png");
    }

    public Identifier getIcon() {
        return icon;
    }

    public App setPreInstalled() {
        preInstalled = true;
        return this;
    }

    public int getID() {
        return appid;
    }

    public String getName() {
        return name;
    }

    public Text getDisplayName() {
        return Text.translatable("ac.app." + name + ".name");
    }

    public final boolean isPreInstalled() {
        return preInstalled;
    }

    /**
     * Creates the client-side UI screen for this app.
     * In the original mod, this returned an AppEnvironment.
     * Now it returns a standard Fabric Screen (which may be a wrapper around a custom widget system).
     */
    @Environment(EnvType.CLIENT)
    public abstract Screen createScreen(Screen parentTerminalScreen);
}
