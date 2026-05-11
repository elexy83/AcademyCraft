package cn.academy.terminal.app;

import cn.academy.terminal.App;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;

public class SkillTreeApp extends App {

    public static final SkillTreeApp INSTANCE = new SkillTreeApp();

    public SkillTreeApp() {
        super("skill_tree");
        setPreInstalled(); // Usually pre-installed or given by default? Original mod it was pre-installed.
    }

    @Environment(EnvType.CLIENT)
    @Override
    public Screen createScreen(Screen parentTerminalScreen) {
        // TODO: Return actual Skill Tree Screen
        return parentTerminalScreen;
    }
}
