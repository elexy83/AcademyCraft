package cn.academy.core.client.ui;

import cn.academy.Resources;
import cn.academy.core.client.ui.TechUI.Page;
import cn.academy.core.client.ui.WirelessData.MatrixData;
import cn.academy.core.client.ui.WirelessData.NodeData;
import cn.academy.core.client.ui.WirelessData.NodeResult;
import cn.academy.core.client.ui.WirelessData.UserResult;
import cn.academy.energy.api.block.IWirelessMatrix;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.util.LocalHelper;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.Component;
import cn.lambdalib2.cgui.component.DrawTexture;
import cn.lambdalib2.cgui.component.ElementList;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.component.TextBox.ConfirmInputEvent;
import cn.lambdalib2.cgui.component.Tint;
import cn.lambdalib2.cgui.event.GainFocusEvent;
import cn.lambdalib2.cgui.event.LeftClickEvent;
import cn.lambdalib2.cgui.event.LostFocusEvent;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.util.Colors;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * object WirelessPage of TechUI.scala. The tiles are BlockEntities implementing the wireless interfaces
 * (TileEntity with IWirelessNode... of the original).
 */
public final class WirelessPage {

    private WirelessPage() {}

    private static Widget wirelessPageTemplate_;

    private static Widget wirelessPageTemplate() {
        if (wirelessPageTemplate_ == null) {
            wirelessPageTemplate_ = TechUI.readxml("page_wireless").getWidget("main");
        }
        return wirelessPageTemplate_;
    }

    private static final Identifier connectedIcon = Resources.getTexture("guis/icons/icon_connected");
    private static final Identifier unconnectedIcon = Resources.getTexture("guis/icons/icon_unconnected");
    private static final Identifier toMatrixIcon = Resources.getTexture("guis/icons/icon_tomatrix");

    private static final LocalHelper local = TechUI.local.subPath("pg_wireless");

    public static final String MSG_FIND_NODES = "find_nodes";
    public static final String MSG_USER_CONNECT = "user_connect";
    public static final String MSG_USER_DISCONNECT = "unlink";
    public static final String MSG_NODE_CONNECT = "node_connect";
    public static final String MSG_NODE_DISCONNECT = "node_disconnect";
    public static final String MSG_FIND_NETWORKS = "find_networks";

    public interface Target {
        String name();
    }

    public interface AvailTarget extends Target {
        void connect(String pass);
        boolean encrypted();
    }

    public interface LinkedTarget extends Target {
        void disconnect();
    }

    /** target: null for None. */
    public static class LinkedInfo extends Component {
        public LinkedTarget target;

        public LinkedInfo(LinkedTarget target) {
            super("LinkedInfo");
            this.target = target;
        }
    }

    private static void rebuildPage(Widget window, LinkedTarget linked, List<AvailTarget> avail) {
        Widget wlist = window.getWidget("panel_wireless/zone_elementlist");
        wlist.removeComponent(ElementList.class);

        ElementList elist = new ElementList();
        wlist.getWidget("element").transform.doesDraw = false;
        Widget elemTemplate = wlist.getWidget("element").copy();

        {
            Widget connectElem = window.getWidget("panel_wireless/elem_connected");

            Identifier icon;
            String name;
            float alpha;
            boolean tintEnabled;
            if (linked != null) {
                icon = connectedIcon;
                name = linked.name();
                alpha = 1.0f;
                tintEnabled = true;
            } else {
                icon = unconnectedIcon;
                name = local.get("not_connected");
                alpha = 0.6f;
                tintEnabled = false;
            }

            connectElem.getWidget("icon_connect").getComponent(DrawTexture.class).texture = icon;
            connectElem.getWidget("icon_connect").getComponent(DrawTexture.class).color.setAlpha(Colors.f2i(alpha));
            connectElem.getWidget("icon_connect").getComponent(Tint.class).enabled = tintEnabled;
            connectElem.getWidget("icon_logo").getComponent(DrawTexture.class).color.setAlpha(Colors.f2i(alpha));
            connectElem.getWidget("text_name").getComponent(TextBox.class).setContent(name);

            connectElem.getWidget("icon_connect").getComponent(LinkedInfo.class).target = linked;
        }

        for (AvailTarget target : avail) {
            Widget instance = elemTemplate.copy();

            Widget passBox = instance.getWidget("input_pass");
            Widget iconKey = instance.getWidget("icon_key");

            Runnable confirm = () -> {
                String password = passBox.getComponent(TextBox.class).content;
                target.connect(password);

                passBox.getComponent(TextBox.class).setContent("");
            };

            instance.getWidget("text_name").getComponent(TextBox.class).setContent(target.name());

            if (target.encrypted()) {
                passBox.listen(ConfirmInputEvent.class, confirm);
                passBox.listen(GainFocusEvent.class,
                    () -> iconKey.getComponent(DrawTexture.class).color.setAlpha(Colors.f2i(1.0f)));
                passBox.listen(LostFocusEvent.class, () -> {
                    iconKey.getComponent(DrawTexture.class).color.setAlpha(Colors.f2i(0.6f));
                });
            } else {
                passBox.transform.doesDraw = false;
                iconKey.transform.doesDraw = false;
            }

            instance.getWidget("icon_connect").listen(LeftClickEvent.class, confirm);

            elist.addWidget(instance);
        }

        wlist.addComponent(elist);
    }

    /** @param node TileEntity with IWirelessNode */
    public static <T extends BlockEntity & IWirelessNode> Page nodePage(T node) {
        Page ret = create();

        World world = node.getWorld();

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            Supplier<Future<Boolean>> newFuture = () -> Future.create((Boolean b) -> rebuild[0].run());

            send(MSG_FIND_NETWORKS, node, Future.create((NodeResult data) -> {
                LinkedTarget linked = data.linked == null ? null : new LinkedTarget() {
                    @Override
                    public void disconnect() {
                        send(MSG_NODE_DISCONNECT, node, newFuture.get());
                    }

                    @Override
                    public String name() {
                        return data.linked.ssid;
                    }
                };

                List<AvailTarget> avail = new ArrayList<>();
                for (MatrixData matrix : data.avail) {
                    IWirelessMatrix tile = matrix.tile(world);
                    if (tile == null) {
                        // The original mapped with `case (matrix, Some(tile))` only: scala.MatchError
                        throw new IllegalStateException("MatchError: no matrix at " + matrix.x + "," + matrix.y + "," + matrix.z);
                    }
                    avail.add(new AvailTarget() {
                        @Override
                        public void connect(String pass) {
                            send(MSG_NODE_CONNECT, node, tile, pass, newFuture.get());
                        }

                        @Override
                        public String name() {
                            return matrix.ssid;
                        }

                        @Override
                        public boolean encrypted() {
                            return matrix.encrypted;
                        }
                    });
                }

                rebuildPage(ret.window(), linked, avail);
            }));
        };

        rebuild[0].run();

        ret.window().getWidget("icon_logo").getComponent(DrawTexture.class).setTex(toMatrixIcon);

        return ret;
    }

    /** @param user TileEntity with IWirelessUser */
    public static Page userPage(BlockEntity user) {
        Page ret = create();

        World world = user.getWorld();

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            Supplier<Future<Boolean>> newFuture = () -> Future.create((Boolean result) -> rebuild[0].run());

            send(MSG_FIND_NODES, user, Future.create((UserResult result) -> {
                IWirelessNode linkedNode = result.linked == null ? null : result.linked.tile(world);
                LinkedTarget linked = linkedNode == null ? null : new LinkedTarget() {
                    @Override
                    public void disconnect() {
                        send(MSG_USER_DISCONNECT, user, newFuture.get());
                    }

                    @Override
                    public String name() {
                        return linkedNode.getNodeName();
                    }
                };

                List<AvailTarget> avail = new ArrayList<>();
                for (NodeData a : result.avail) {
                    IWirelessNode node = a.tile(world);
                    boolean enc = a.encrypted;
                    if (node != null) {
                        avail.add(new AvailTarget() {
                            @Override
                            public void connect(String pass) {
                                send(MSG_USER_CONNECT, user, node, pass, newFuture.get());
                            }

                            @Override
                            public String name() {
                                return node.getNodeName();
                            }

                            @Override
                            public boolean encrypted() {
                                return enc;
                            }
                        });
                    }
                }

                rebuildPage(ret.window(), linked, avail);
            }));
        };

        rebuild[0].run();

        return ret;
    }

    /** private apply() of the original. */
    private static Page create() {
        Widget widget = wirelessPageTemplate().copy();

        TechUI.breathe(widget.getWidget("icon_logo"));

        Widget wirelessPanel = widget.getWidget("panel_wireless");

        Widget wlist = wirelessPanel.getWidget("zone_elementlist");

        Supplier<ElementList> elist = () -> wlist.getComponent(ElementList.class);
        wirelessPanel.getWidget("btn_arrowup").listen(LeftClickEvent.class, () -> elist.get().progressLast());
        wirelessPanel.getWidget("btn_arrowdown").listen(LeftClickEvent.class, () -> elist.get().progressNext());

        Widget connectIcon = widget.getWidget("panel_wireless/elem_connected/icon_connect");
        connectIcon.addComponent(new LinkedInfo(null));
        connectIcon.listen(LeftClickEvent.class, () -> {
            LinkedTarget target = connectIcon.getComponent(LinkedInfo.class).target;
            if (target != null) {
                target.disconnect();
            }
        });

        return new Page("wireless", widget);
    }

    private static void send(String msg, Object... pars) {
        NetworkMessage.sendToServer(WirelessNetDelegate.INSTANCE, msg, pars);
    }

}
