package cn.academy.core.client.ui;

import cn.academy.Resources;
import cn.academy.core.client.ui.TechUI.Page;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.DrawTexture;

/**
 * object InventoryPage of TechUI.scala.
 */
public final class InventoryPage {

    private InventoryPage() {}

    private static Widget template_;

    private static Widget template() {
        if (template_ == null) {
            template_ = TechUI.readxml("page_inv").getWidget("main");
        }
        return template_;
    }

    public static Page apply(String name) {
        Page ret = apply(template().copy());
        ret.window().getWidget("ui_block").getComponent(DrawTexture.class)
            .setTex(Resources.getTexture("guis/ui/ui_" + name));
        return ret;
    }

    public static Page apply(Widget ret) {
        for (Widget w : ret.getDrawList()) {
            if (w.getName().startsWith("ui_")) {
                TechUI.breathe(w);
            }
        }

        return new Page("inv", ret);
    }

}
