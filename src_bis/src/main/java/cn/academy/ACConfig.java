package cn.academy;

import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.PlayerEvent;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.ResourceUtils;
import cn.lambdalib2.util.Side;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Gameplay data config (HOCON, assets/academy/config/default.conf), overridable by config/academy-craft-data.conf.
 * The server sends its config to clients on login, like the original (MessageConfig).
 */
public final class ACConfig {

    private ACConfig() {}

    private static Config config;

    private static String lastError = null;

    private static final String MSG_SYNC = "sync_config";

    private static void __init() {
        Logger log = AcademyCraft.log;

        Identifier defaultRes = Identifier.of("academy", "config/default.conf");

        Reader reader = new InputStreamReader(ResourceUtils.getResourceStream(defaultRes), StandardCharsets.UTF_8);

        config = ConfigFactory.parseReader(reader);

        File customFile = FabricLoader.getInstance().getConfigDir().resolve("academy-craft-data.conf").toFile();
        if (!customFile.isFile()) {
            try {
                customFile.getParentFile().mkdirs();
                Files.copy(ResourceUtils.getResourceStream(defaultRes), customFile.toPath());
            } catch (IOException ex) {
                log.error("Error when copying config template to config folder", ex);
            }
        }

        try {
            Config customConfig = ConfigFactory.parseFile(customFile);

            config = customConfig.withFallback(config);
        } catch (RuntimeException ex) {
            log.error("An error occured parsing custom config", ex);
            lastError = ex.toString();
        }
    }

    public static void updateConfig(Config cfg) {
        if (cfg == null)
            __init();
        else
            config = cfg;
    }

    /** FMLInitializationEvent callback of the original. */
    static void __onInit() {
        instance();

        MinecraftForge.EVENT_BUS.register(new LoginEvents());
    }

    public static Config instance() {
        synchronized (ACConfig.class) {
            if (config == null) {
                __init();
            }

            return config;
        }
    }

    /**
     * @return Last error, will clear the error storage. null if no error.
     */
    public static String fetchLastError() {
        String ret = lastError;
        lastError = null;
        return ret;
    }

    @Listener(channel = MSG_SYNC, side = Side.CLIENT)
    private static void hReceiveConfig(String rendered) {
        updateConfig(ConfigFactory.parseString(rendered));
    }

    public static class LoginEvents {
        @SubscribeEvent
        public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent evt) {
            String err = fetchLastError();

            if (err != null) {
                evt.player.sendMessage(Text.translatable("ac.data_config_parse_fail"));
                evt.player.sendMessage(Text.translatable(err));
            }
            if (!evt.player.getWorld().isClient) {
                NetworkMessage.sendTo(evt.player, NetworkMessage.staticCaller(ACConfig.class), MSG_SYNC,
                        instance().root().render());
            }
        }
    }

}
