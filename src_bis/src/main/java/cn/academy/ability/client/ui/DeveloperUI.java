package cn.academy.ability.client.ui;

import cn.academy.ability.client.ui.Common.Cover;
import cn.academy.ability.client.ui.Common.RebuildEvent;
import cn.academy.ability.client.ui.Common.TreeScreen;
import cn.academy.ability.develop.IDeveloper;
import cn.lambdalib2.cgui.CGuiScreen;
import cn.lambdalib2.cgui.Widget;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/**
 * object DeveloperUI of SkillTree.scala (client only).
 */
public final class DeveloperUI {

    private DeveloperUI() {}

    public static CGuiScreen apply(IDeveloper tile) {
        CGuiScreen ret = new TreeScreen() {
            @Override
            public void removed() {
                // onGuiClosed
                tile.onGuiClosed();
                super.removed();
            }

            // Close the link page if we are opening that, otherwise delegate down
            @Override
            public boolean keyPressed(int key, int scanCode, int modifiers) {
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    Widget page = gui.getWidget("link_page");
                    if (page != null) {
                        page.getComponent(Cover.class).end();
                        return true;
                    } else {
                        return super.keyPressed(key, scanCode, modifiers);
                    }
                } else {
                    return super.keyPressed(key, scanCode, modifiers);
                }
            }
        };

        Runnable build = () -> {
            ret.getGui().clear();
            ret.getGui().addWidget("main", Common.initialize(tile, ret.getGui()));
        };

        ret.getGui().listen(RebuildEvent.class, (w, event) -> build.run());

        build.run();

        return ret;
    }

    /** Minecraft.getMinecraft().displayGuiScreen(DeveloperUI.apply(developer)) of the original (client). */
    public static void display(IDeveloper developer) {
        MinecraftClient.getInstance().setScreen(apply(developer));
    }

}
