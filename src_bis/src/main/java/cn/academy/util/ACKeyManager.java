package cn.academy.util;

import cn.academy.AcademyCraft;
import cn.academy.event.ConfigModifyEvent;
import cn.lambdalib2.config.Configuration;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.input.KeyHandler;
import cn.lambdalib2.input.KeyManager;

/**
 * Key manager whose keys are stored in AcademyCraft's config (client only).
 */
public class ACKeyManager extends KeyManager {

    public static KeyManager instance = new ACKeyManager();

    @Override
    protected Configuration getConfig() {
        return AcademyCraft.config;
    }

    @SubscribeEvent
    public void onConfigModified(ConfigModifyEvent event) {
        if (event.property.isIntValue())
            resetBindingKey(event.property.getName(), event.property.getInt());
    }

    @Override
    public void addKeyHandler(String name, String keyDesc, int defKeyID, boolean global, KeyHandler handler) {
        super.addKeyHandler(name, keyDesc, defKeyID, global, handler);
        cn.academy.terminal.app.settings.SettingsUI.addProperty(cn.academy.terminal.app.settings.PropertyElements.KEY,
                "keys", name, defKeyID, false);
    }

    private ACKeyManager() {}
}
