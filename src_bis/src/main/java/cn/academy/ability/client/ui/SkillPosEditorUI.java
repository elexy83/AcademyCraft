package cn.academy.ability.client.ui;

import cn.academy.AcademyCraft;
import cn.academy.Resources;
import cn.academy.ability.Skill;
import cn.academy.ability.client.ui.Common.RebuildEvent;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.cgui.CGui;
import cn.lambdalib2.cgui.CGuiScreen;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.DrawTexture;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.component.TextBox.ConfirmInputEvent;
import cn.lambdalib2.input.KeyHandler;
import cn.lambdalib2.input.KeyManager;
import cn.lambdalib2.render.font.IFont.FontOption;
import cn.lambdalib2.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.DoubleConsumer;

/**
 * object SkillPosEditorUI of SkillTree.scala (client only, debug mode).
 */
public final class SkillPosEditorUI {

    private SkillPosEditorUI() {}

    /** @StateEventCallback __init(FMLInitializationEvent). Keyboard.KEY_RMENU → right alt. */
    public static void init() {
        if (AcademyCraft.DEBUG_MODE) KeyManager.dynamic.addKeyHandler("skill_tree_pos_editor", GLFW.GLFW_KEY_RIGHT_ALT, new KeyHandler() {
            @Override
            public void onKeyDown() {
                MinecraftClient.getInstance().setScreen(SkillPosEditorUI.apply());
            }
        });
    }

    public static CGuiScreen apply() {
        CGuiScreen ret = Common.newScreen();
        CGui gui = ret.getGui();

        Runnable[] build = new Runnable[1];
        build[0] = () -> {
            gui.clear();

            Widget main = Common.initialize(gui);

            ret.getGui().addWidget(main);

            main.removeWidget("parent_left");

            AbilityData aData = AbilityData.get(MinecraftClient.getInstance().player);
            if (aData.hasCategory()) {
                List<Skill> skills = aData.getCategory().getSkillList();
                for (int idx = 0; idx < skills.size(); ++idx) {
                    Skill skill = skills.get(idx);
                    int y = 5 + idx * 12;
                    Widget box0 = new Widget().size(40, 10).pos(20, y)
                        .addComponent(Resources.newTextBox(new FontOption(8)).setContent(skill.getName()));

                    Widget box1 = box(gui, skill.guiX, newX -> skill.guiX = (float) newX).pos(70, y);
                    Widget box2 = box(gui, skill.guiY, newY -> skill.guiY = (float) newY).pos(93, y);

                    gui.addWidget(box0);
                    gui.addWidget(box1);
                    gui.addWidget(box2);
                }
            }
        };

        build[0].run();
        gui.listen(RebuildEvent.class, (w, event) -> build[0].run());

        return ret;
    }

    private static Widget box(CGui gui, double init, DoubleConsumer callback) {
        TextBox text = Resources.newTextBox(new FontOption(8)).setContent(Double.toString(init));
        text.allowEdit();

        Widget ret = new Widget().size(20, 10)
            .addComponent(new DrawTexture().setTex((Identifier) null).setColor(Colors.fromFloat(.3f, .3f, .3f, .3f)))
            .addComponent(text)
            .listen(ConfirmInputEvent.class, (w, evt) -> {
                try {
                    double num = Double.parseDouble(text.content);
                    callback.accept(num);
                    gui.postEvent(new RebuildEvent());
                } catch (NumberFormatException e) {
                }
            });

        return ret;
    }

}
