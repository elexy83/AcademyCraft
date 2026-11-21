package cn.academy.crafting.client.ui;

import cn.academy.Resources;
import cn.academy.block.TileAbilityInterferer;
import cn.academy.block.container.ContainAbilityInterferer;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.TechUI.Page;
import cn.academy.core.client.ui.WirelessPage;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.Component;
import cn.lambdalib2.cgui.component.DrawTexture;
import cn.lambdalib2.cgui.component.ElementList;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.component.TextBox.ConfirmInputEvent;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.event.LeftClickEvent;
import cn.lambdalib2.cgui.event.LostFocusEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.util.Identifier;

import java.util.Collection;
import java.util.TreeSet;
import java.util.function.Consumer;

import static cn.academy.block.AbilityInterf.*;

/**
 * Port of GuiAbilityInterferer.scala.
 */
public final class GuiAbilityInterferer {

    private GuiAbilityInterferer() {}

    private static Widget template_;

    static Widget template() {
        if (template_ == null) {
            template_ = CGUIDocument.read(Resources.getGui("rework/page_interfere")).getWidget("main");
        }
        return template_;
    }

    static final Identifier buttonOn = Resources.getTexture("guis/button/button_switch_on");
    static final Identifier buttonOff = Resources.getTexture("guis/button/button_switch_off");

    /** case class Element(playerName: String) extends Component("Element") */
    static class Element extends Component {
        final String playerName;

        Element(String playerName) {
            super("Element");
            this.playerName = playerName;
        }
    }

    /** class Area(var focus: Option[Widget]) extends Component("Area") */
    static class Area extends Component {
        Widget focus;

        Area(Widget focus) {
            super("Area");
            this.focus = focus;
        }
    }

    public static ContainerUI apply(ContainAbilityInterferer container) {
        Widget window = template().copy();
        TileAbilityInterferer tile = container.tile;

        {
            Widget listPanel = window.getWidget("panel_whitelist");
            Widget listArea = listPanel.getWidget("zone_whitelist");

            Widget element = listArea.getWidget("element");
            Area area = new Area(null);

            listArea.removeWidget("element");
            listArea.addComponent(area);

            Consumer<Collection<String>> update = whitelist -> {
                listArea.removeComponent(ElementList.class);
                area.focus = null;

                ElementList elist = new ElementList();

                for (String name : whitelist) {
                    Widget instance = element.copy();
                    DrawTexture dt = instance.getComponent(DrawTexture.class);
                    dt.color.setAlpha(Colors.f2i(0.7f));

                    instance.getWidget("element_name").getComponent(TextBox.class).content = name;
                    instance.listen(FrameEvent.class, () -> dt.color.setAlpha(Colors.f2i(
                        area.focus != null && area.focus == instance ? 1.0f : 0.7f)));
                    instance.listen(LeftClickEvent.class, () -> area.focus = instance);
                    instance.addComponent(new Element(name));

                    elist.addWidget(instance);
                }

                listArea.addComponent(elist);
            };

            Consumer<Collection<String>> sendUpdate = whitelist ->
                tile.setWhitelistClient(whitelist, () -> update.accept(whitelist));

            listPanel.getWidget("btn_up").listen(LeftClickEvent.class,
                () -> listArea.getComponent(ElementList.class).progressLast());
            listPanel.getWidget("btn_down").listen(LeftClickEvent.class,
                () -> listArea.getComponent(ElementList.class).progressNext());
            listPanel.getWidget("btn_add").listen(LeftClickEvent.class, () -> {
                Widget box = new Widget().size(40, 10).pos(50, 5)
                    .addComponent(new DrawTexture((Identifier) null).setColor(new Color(255, 255, 255, 50)))
                    .addComponent(Resources.newTextBox().allowEdit());

                box.listen(ConfirmInputEvent.class, () -> {
                    String str = box.getComponent(TextBox.class).content;
                    if (!str.equals("")) {
                        TreeSet<String> set = new TreeSet<>(tile.whitelist());
                        set.add(str);
                        sendUpdate.accept(set);
                    }
                    box.dispose();
                });
                box.listen(LostFocusEvent.class, () -> box.dispose());
                listPanel.addWidget(box);
                box.gainFocus();
            });
            listPanel.getWidget("btn_remove").listen(LeftClickEvent.class, (w, e) -> {
                Widget widget = listArea.getComponent(Area.class).focus;
                if (widget != null) {
                    String name = widget.getComponent(Element.class).playerName;
                    TreeSet<String> set = new TreeSet<>(tile.whitelist());
                    set.remove(name);
                    sendUpdate.accept(set);
                }
            });

            update.accept(tile.whitelist());
        }

        {
            Widget button = window.getWidget("panel_config/element_switch/element_btn_switch");
            DrawTexture texture = button.getComponent(DrawTexture.class);
            Color color = texture.color;
            boolean[] state = { tile.enabled() };

            Consumer<Boolean> setState = state2 -> {
                state[0] = state2;

                int lum = Colors.f2i(state[0] ? 1 : 0.6f);
                color.setRed(lum);
                color.setGreen(lum);
                color.setBlue(lum);

                texture.texture = state[0] ? buttonOn : buttonOff;
            };

            setState.accept(state[0]);

            button.listen(LeftClickEvent.class, () -> {
                tile.setEnabledClient(!state[0], () -> setState.accept(!state[0]));
            });
            button.listen(FrameEvent.class, () -> tile.enabled());
        }

        {
            Widget elemRange = window.getWidget("panel_config/element_range");

            Consumer<Double> updateRange = value ->
                elemRange.getWidget("element_text_range").getComponent(TextBox.class).content = value.toString();

            updateRange.accept(tile.range());

            elemRange.getWidget("element_btn_left").listen(LeftClickEvent.class, handle(tile, -10, updateRange));
            elemRange.getWidget("element_btn_right").listen(LeftClickEvent.class, handle(tile, 10, updateRange));
        }

        Page invPage = InventoryPage.apply(window);
        Page wirelessPage = WirelessPage.userPage(tile);
        ContainerUI ret = new ContainerUI(container, invPage, wirelessPage);
        ret.infoPage.histogram(TechUI.histEnergy(tile::getEnergy, tile.getMaxEnergy()));
        return ret;
    }

    private static Runnable handle(TileAbilityInterferer tile, int delta, Consumer<Double> updateRange) {
        return () -> {
            double newValue = MathUtils.clampd(minRange, maxRange, tile.range() + delta);
            tile.setRangeClient(newValue, () -> updateRange.accept(newValue));
        };
    }

}
