package cn.academy.terminal.app;

import cn.academy.ability.client.ui.SkillTreeAppUI;
import cn.academy.terminal.App;
import cn.academy.terminal.AppEnvironment;
import cn.academy.terminal.RegApp;
import net.minecraft.client.MinecraftClient;
import cn.lambdalib2.util.Side;

/**
 * @author WeAthFolD
 */
public class AppSkillTree extends App {
    
    @RegApp
    public static AppSkillTree instance = new AppSkillTree();

    public AppSkillTree() {
        super("skill_tree");
    }

    @Override
        public AppEnvironment createEnvironment() {
        return new AppEnvironment() {
                        @Override
            public void onStart() {
                MinecraftClient.getInstance().setScreen(SkillTreeAppUI.apply());
            }
        };
    }

}