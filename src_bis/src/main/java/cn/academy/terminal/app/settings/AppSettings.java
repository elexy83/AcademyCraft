package cn.academy.terminal.app.settings;

import cn.academy.terminal.App;
import cn.academy.terminal.AppEnvironment;
import cn.academy.terminal.RegApp;
import cn.lambdalib2.util.Side;
import net.minecraft.client.MinecraftClient;

/**
 * @author WeAthFolD
 *
 */
public class AppSettings extends App {

    @RegApp(priority = -1)
    public static AppSettings instance = new AppSettings();
    
    private AppSettings() {
        super("settings");
        setPreInstalled();
    }

    @Override
        public AppEnvironment createEnvironment() {
        return new AppEnvironment() {
            @Override
                        public void onStart() {
                MinecraftClient.getInstance().setScreen(new SettingsUI());
            }
        };
    }
}