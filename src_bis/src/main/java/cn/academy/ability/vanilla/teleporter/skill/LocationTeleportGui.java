package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.Resources;
import cn.academy.client.sound.ACSounds;
import cn.lambdalib2.cgui.CGui;
import cn.lambdalib2.cgui.CGuiScreen;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.WidgetContainer;
import cn.lambdalib2.cgui.component.Component;
import cn.lambdalib2.cgui.component.DrawTexture;
import cn.lambdalib2.cgui.component.ElementList;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.component.TextBox.ConfirmInputEvent;
import cn.lambdalib2.cgui.component.Tint;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.event.LeftClickEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.render.font.IFont;
import cn.lambdalib2.render.font.IFont.FontAlign;
import cn.lambdalib2.render.font.IFont.FontOption;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.HudUtils;
import cn.lambdalib2.util.MathUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * object Gui and class Gui of LocationTeleport.scala: the location menu (client only).
 * <p>
 * Kept from the original: dimensionNameMap gives the dimension's number (the provider's getDimension), so a location
 * shows its dimension as "0 (#0)".
 */
public class LocationTeleportGui extends CGuiScreen {

    // object Gui

    private static WidgetContainer template_;

    static WidgetContainer template() {
        if (template_ == null) {
            template_ = CGUIDocument.read(Resources.getGui("loctele_new"));
        }
        return template_;
    }

    static String dimensionNameMap(int dimID) {
        // DimensionManager.createProviderFor(dimID).getDimension
        return String.valueOf(dimID);
    }

    static final double ElemTimeStep = 0.06;

    static class Blend {
        private final double initTime = GameTimer.getTime();
        private final double timeOffset, length;

        Blend(double timeOffset, double length) {
            this.timeOffset = timeOffset;
            this.length = length;
        }

        float alpha() {
            double dt = (GameTimer.getTime() - initTime) / 1.0 - timeOffset;
            return (float) MathUtils.clampd(0, 1, dt / length);
        }
    }

    static final class DefColors {
        static final float AlphaNormal = 0.1f;
        static final float AlphaHighlight = 0.4f;
        static final Color TextNormal = c(0xffc1cfd5);
        static final Color TextHighlight = c(0xff2e3b41);
        static final Color TextDisabled = c(0xffa2a2a2);

        private static Color c(int hex) {
            int a = (hex & 0xff000000)>>24;
            int r = (hex & 0x00ff0000)>>16;
            int g = (hex & 0x0000ff00)>>8;
            int b = (hex & 0x000000ff)>>0;
            return new Color(r,g,b,a);
        }
    }

    static class MessageTab extends Component {
        final int textSize = 40;
        final int lineHeight = 42;
        final int ymargin = 20;
        final int xmargin = 20;
        final FontOption fontOption = new FontOption(textSize, FontAlign.RIGHT, DefColors.TextNormal);
        final IFont font = Resources.font();

        List<String> text = List.of();

        MessageTab() {
            super("MessageTab");
            listen(FrameEvent.class, (w, evt) -> {
                for (int idx = 0; idx < text.size(); ++idx) {
                    float y = ymargin + lineHeight * idx;
                    font.draw(text.get(idx), widget.transform.width - xmargin, y, fontOption);
                }
            });
        }

        void updateText(List<String> t) {
            text = t;
            if (t.isEmpty()) {
                widget.transform.doesDraw = false;
            } else {
                widget.transform.doesDraw = true;
                float width = 0;
                for (String s : text) {
                    width = Math.max(width, font.getTextWidth(s, fontOption));
                }
                width += xmargin * 2;
                float height = text.size() * lineHeight + ymargin * 2;
                widget.size(width, height);
            }
        }
    }

    interface HintMessage {
        double ypos();

        List<String> message();

        /**
         * @return Whether this message is available. Non-available message will be dropped.
         */
        boolean available();
    }

    /** displayGuiScreen(new Gui) of the original, for the common code (client only). */
    static void display() {
        MinecraftClient.getInstance().setScreen(new LocationTeleportGui());
    }

    // class Gui

    final Widget root;
    final Widget info;
    final Widget list;

    final PlayerEntity player;
    final LocTeleportData data;

    HintMessage currentMessage = null;

    public LocationTeleportGui() {
        root = template().getWidget("root").copy();
        info = root.getWidget("info");
        list = root.getWidget("menu/list");
        player = MinecraftClient.getInstance().player;
        data = LocTeleportData.get(player);

        { // hide templates
            Widget elem_template = list.getWidget("elem_template");
            Widget add_template = list.getWidget("add_template");

            elem_template.transform.doesDraw = false;
            add_template.transform.doesDraw = false;
        }

        { // blend in menu
            Widget menu = root.getWidget("menu");
            Blend blend = new Blend(0, 0.4);
            float maxHeight = menu.transform.height;
            menu.transform.height = 0;
            menu.listen(FrameEvent.class, (w, e) -> {
                menu.transform.height = (float) (blend.alpha() * maxHeight);
            });
        }

        { // Initialize info area
            info.addComponent(new MessageTab());
            info.getComponent(MessageTab.class).updateText(List.of());

            info.listen(FrameEvent.class, (w, e) -> {
                if (currentMessage != null && !currentMessage.available()) {
                    setMessage(null);
                }
            });
        }

        updateList(data.locations());

        getGui().addWidget(root);
    }

    void wrapBack(Widget ret, int n, Supplier<List<String>> msg) {
        ret.removeComponent(Tint.class);

        Blend blend = new Blend(n * ElemTimeStep, 0.2);
        boolean[] lastHovering = { false };
        ret.listen(FrameEvent.class, (w, e) -> {
            boolean hovering;
            {
                CGui gui = ret.getGui();
                hovering = ret.isPointWithin(gui.getMouseX(), gui.getMouseY());
            }

            if (!lastHovering[0] && hovering) {
                lastHovering[0] = true;
                final double ypos = ret.y;
                setMessage(new HintMessage() {
                    private List<String> message;

                    @Override
                    public boolean available() {
                        return lastHovering[0];
                    }

                    @Override
                    public double ypos() {
                        return ypos;
                    }

                    @Override
                    public List<String> message() {
                        if (message == null) {
                            message = msg.get();
                        }
                        return message;
                    }
                });
            }

            float alpha0 = blend.alpha() * (hovering ? DefColors.AlphaHighlight : DefColors.AlphaNormal);

            Colors.bindToGL(Colors.whiteBlend(alpha0));//TODO need support
            HudUtils.colorRect(0, 0, ret.transform.width, ret.transform.height);

            lastHovering[0] = hovering;
        });
    }

    void wrapButton(Widget target, int n, double offset, Runnable clickCallback) {
        Color color = new Color(DefColors.TextNormal);
        color.setAlpha(0);
        target.getComponent(DrawTexture.class).color = color;

        Blend blend = new Blend(n * ElemTimeStep + offset, 0.1);
        target.listen(FrameEvent.class, (w, evt) -> {
            double a0 = evt.hovering ? 1.0 : 0.7;
            color.setAlpha((int) (a0 * blend.alpha() * 255));
        });
        target.listen(LeftClickEvent.class, (w, e) -> clickCallback.run());
    }

    private void setMessage(HintMessage value) {
        double ypos;
        List<String> texts;
        if (value != null) {
            ypos = value.ypos();
            texts = value.message();
        } else {
            ypos = 0.0;
            texts = List.of();
        }

        currentMessage = value;
        gui.moveWidgetToAbsPos(info, info.x, (float) ypos);
        info.getComponent(MessageTab.class).updateText(texts);
        gui.updateWidget(info);
    }

    private void updateList(List<Location> locations) {
        list.removeComponent(ElementList.class);

        ElementList compList = new ElementList();
        compList.spacing = 2;
        for (Location l : locations) {
            compList.addWidget(newElem(l, compList.getSubWidgets().size()));
        }
        compList.addWidget(newAdd(compList.size()));

        list.addComponent(compList);
    }

    private Widget newElem(Location location, int count) {
        Widget ret = list.getWidget("elem_template").copy();
        ret.transform.doesDraw = true;

        TextBox textBox = ret.getWidget("text").getComponent(TextBox.class);
        textBox.setContent(location.name);

        String stat = LocationTeleport.INSTANCE.getPerformStat(player, location);
        float cp = LocationTeleport.INSTANCE.getConsumption(player, location)[1];

        List<String> message;
        {
            String dimensionName = dimensionNameMap(location.dim);
            List<String> result0 = new ArrayList<>(List.of(dimensionName + " (#" + location.dim + ")",
                String.format("(%.0f, %.0f, %.0f)", location.x, location.y, location.z),
                String.format("%.0f CP", cp)));
            if (stat != null) {
                result0.add(stat);
            }
            message = result0;
        }

        wrapBack(ret, count, () -> message);

        if (stat == null) {
            wrapButton(ret.getWidget("btn_teleport"), count, 0.03,
                () -> {
                    client.setScreen(null);
                    ACSounds.playClient(player, "tp.tp", SoundCategory.AMBIENT, .5f);
                    LTNetDelegate.send(LTNetDelegate.MSG_PERFORM, player, location);
                });
        } else {
            ret.removeWidget("btn_teleport");
            ret.getWidget("text").getComponent(TextBox.class).option.color.set(0xa2, 0xa2, 0xa2);
        }

        wrapButton(ret.getWidget("btn_remove"), count, 0.05, () -> {
            LTNetDelegate.send(LTNetDelegate.MSG_REMOVE, player, location.id,
                Future.create((List<Location> l) -> updateList(l)));
        });

        {
            Widget wid = ret.getWidget("text");
            TextBox text = wid.getComponent(TextBox.class);
            text.option.color.setAlpha((int) (0 * 255));

            Blend blend = new Blend(count * ElemTimeStep + 0.1, 0.1);
            wid.listen(FrameEvent.class, (w, e) -> {
                text.option.color.setAlpha((int) (blend.alpha() * 255));
            });
        }

        return ret;
    }

    private Widget newAdd(int count) {
        Widget ret = list.getWidget("add_template").copy();

        List<String> message;
        {
            int dimID = LocationTeleport.dimensionId(player.getWorld());
            String name = dimensionNameMap(dimID);
            message = List.of(name + " (#" + dimID + ")",
                String.format("(%.0f, %.0f, %.0f)", player.getX(), player.getY(), player.getZ()));
        }

        wrapBack(ret, count, () -> message);

        Blend blend = new Blend(count * ElemTimeStep, 0.2);
        Widget inputText = ret.getWidget("input_text");
        TextBox textBox = inputText.getComponent(TextBox.class);

        textBox.option.color.setAlpha((int) (0 * 255));
        inputText.listen(FrameEvent.class, (w, e) -> {
            textBox.option.color.setAlpha((int) (blend.alpha() * (inputText.isFocused() ? 0.8 : 0.4) * 255));
        });

        ret.listen(LeftClickEvent.class, (w, e) -> {
            if (!inputText.isFocused()) {
                textBox.allowEdit = true;
                textBox.content = "";
                getGui().gainFocus(inputText);
            }
        });

        Runnable confirmInput = () -> {
            String content = inputText.getComponent(TextBox.class).content;
            LTNetDelegate.send(LTNetDelegate.MSG_ADD, player, content.substring(0, Math.min(16, content.length())),
                Future.create((List<Location> l) -> updateList(l)));
            gui.removeFocus();
            textBox.allowEdit = false;
            textBox.content = "Add...";
        };

        inputText.listen(ConfirmInputEvent.class, (w, e) -> confirmInput.run());
        wrapButton(ret.getWidget("btn_confirm"), count, 0.0, confirmInput);

        return ret;
    }

    /** doesGuiPauseGame of 1.12 */
    @Override
    public boolean shouldPause() {
        return false;
    }

}
