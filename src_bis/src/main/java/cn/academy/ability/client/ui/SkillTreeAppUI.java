package cn.academy.ability.client.ui;

import cn.lambdalib2.cgui.CGuiScreen;

/**
 * object SkillTreeAppUI of SkillTree.scala (client only).
 */
public final class SkillTreeAppUI {

    private SkillTreeAppUI() {}

    public static CGuiScreen apply() {
        CGuiScreen ret = Common.newScreen();

        ret.getGui().addWidget(Common.initialize(ret.getGui()));

        return ret;
    }
}
