package cn.academy.terminal.app.settings;

import cn.academy.AcademyCraft;
import cn.lambdalib2.cgui.CGuiScreen;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.WidgetContainer;
import cn.lambdalib2.cgui.component.DragBar;
import cn.lambdalib2.cgui.component.ElementList;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.event.DragEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.util.I18n;
import cn.lambdalib2.util.Side;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

/**
 * @author WeAthFolD
 */
public class SettingsUI extends CGuiScreen {

    static WidgetContainer document;

    private static Map<String, List<UIProperty>> properties = new HashMap<>();
    static {
        addProperty(PropertyElements.CHECKBOX, "generic", "attackPlayer", true, true);
        addProperty(PropertyElements.CHECKBOX, "generic", "destroyBlocks", true, true);
        addProperty(PropertyElements.CHECKBOX, "generic", "headsOrTails", false, false);
        addProperty(PropertyElements.CHECKBOX, "generic", "useMouseWheel", false, false);
    }

    /** @StateEventCallback __init (loaded on first use) */
    private static void __init() {
        if (document == null)
            document = CGUIDocument.read(Identifier.of("academy:guis/settings.xml"));
    }

    public static void addProperty(IPropertyElement elem, String cat, String id, Object defValue, boolean singlePlayer) {
        add(cat, new UIProperty.Config(elem, cat, id, defValue, singlePlayer));
    }

    public static void addCallback(String id, String cat, Runnable callback, boolean singlePlayer) {
        add(cat, new UIProperty.Callback(PropertyElements.CALLBACK, id, callback, singlePlayer));
    }

    private static void add(String cat, UIProperty prop) {
        List<UIProperty> list = properties.get(cat);
        if(list == null)
            properties.put(cat, list = new ArrayList<>());
        list.add(prop);
    }

    public SettingsUI() {
        initPages();
    }

    /** onGuiClosed of 1.12 */
    @Override
    public void removed() {
        AcademyCraft.config.save();
        super.removed();
    }

    private void initPages() {
        __init();
        Widget main = document.getWidget("main").copy();

        Widget area = main.getWidget("area");

        boolean singlePlayer = MinecraftClient.getInstance().isInSingleplayer();

        ElementList list = new ElementList();
        {
            for(Entry<String, List<UIProperty>> entry : properties.entrySet()) {
                Widget head = document.getWidget("t_cathead").copy();
                TextBox.get(head.getWidget("text")).setContent(local("cat." + entry.getKey()));
                list.addWidget(head);

                for(UIProperty prop : entry.getValue()) {
                    if(!prop.singlePlayer || singlePlayer)
                        list.addWidget(prop.element.getWidget(prop));
                }

                Widget placeholder = new Widget();
                placeholder.transform.setSize(10, 20);
                list.addWidget(placeholder);
            }
        }
        area.addComponent(list);

        Widget bar = main.getWidget("scrollbar");
        bar.listen(DragEvent.class, (w, e) ->
        {
            list.setProgress((int) (list.getMaxProgress() * DragBar.get(w).getProgress()));
        });

        gui.addWidget(main);
    }

    private String local(String id) {
        return I18n.format("ac.settings." + id);
    }

}