package cn.academy.misc.media;

import cn.academy.terminal.App;
import cn.academy.terminal.AppEnvironment;
import cn.academy.terminal.AppRegistry;
import net.minecraft.client.MinecraftClient;

/**
 * object MediaApp of MediaApp.scala (and MediaAppInit, which registers it at preInit).
 */
public final class MediaApp extends App {

    public static final MediaApp INSTANCE = new MediaApp();

    private MediaApp() {
        super("media_player");
    }

    /** MediaAppInit.init(FMLPreInitializationEvent) */
    public static void init() {
        AppRegistry.register(INSTANCE);
    }

    @Override
    public AppEnvironment createEnvironment() {
        return new AppEnvironment() {
            @Override
            public void onStart() {
                MinecraftClient.getInstance().setScreen(new MediaGui());
            }
        };
    }

}
