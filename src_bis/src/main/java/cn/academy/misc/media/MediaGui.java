package cn.academy.misc.media;

import cn.academy.Resources;
import cn.academy.misc.media.MediaBackend.PlayInfo;
import cn.lambdalib2.cgui.CGuiScreen;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.WidgetContainer;
import cn.lambdalib2.cgui.component.DragBar;
import cn.lambdalib2.cgui.component.DrawTexture;
import cn.lambdalib2.cgui.component.ElementList;
import cn.lambdalib2.cgui.component.ProgressBar;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.component.TextBox.ConfirmInputEvent;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.event.LeftClickEvent;
import cn.lambdalib2.cgui.event.LostFocusEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * @author WeAthFolD
 * <p>
 * MediaGui.scala (client only).
 */
public class MediaGui extends CGuiScreen {

    // object MediaGuiInit: lazy val document
    private static WidgetContainer document_;

    private static WidgetContainer document() {
        if (document_ == null) {
            document_ = CGUIDocument.read(Resources.getGui("media_player"));
        }
        return document_;
    }

    final MediaBackend backend;

    final Identifier T_PLAY = Resources.getTexture("guis/apps/media_player/play");
    final Identifier T_PAUSE = Resources.getTexture("guis/apps/media_player/pause");

    final Widget pageMain;

    final MediaAcquireData data;
    final List<Media> allInstalled;

    public MediaGui() {
        backend = MediaBackend.get(thePlayer());
        pageMain = document().getWidget("back").copy();
        data = MediaAcquireData.get(thePlayer());
        allInstalled = MediaManager.allMedias().stream().filter(data::isInstalled).collect(Collectors.toList());

        { // Init media elements
            Widget area = pageMain.getWidget("area");
            ElementList list = new ElementList();

            for (Media media : allInstalled) {
                Widget ret = document().getWidget("back/t_one").copy();
                ret.transform.doesDraw = true;

                ret.getWidget("icon").getComponent(DrawTexture.class).texture = media.cover;
                ret.getWidget("title").getComponent(TextBox.class).content = media.name();
                ret.getWidget("desc").getComponent(TextBox.class).content = media.desc();
                ret.getWidget("time").getComponent(TextBox.class).content = media.displayLength();

                ret.listen(LeftClickEvent.class, (w, e) -> {
                    backend.play(media);
                    updatePlayDisplay();
                });

                if (media.external) {
                    wrapEdit(ret.getWidget("btn_edit_name"), ret.getWidget("title"), newName -> media.propExternalName().set(newName));
                    wrapEdit(ret.getWidget("btn_edit_desc"), ret.getWidget("desc"), newDesc -> media.propExternalDesc().set(newDesc));
                }

                list.addWidget(ret);
            }

            area.addComponent(list);
        }

        { // Update every 500ms
            double[] lastTest = { GameTimer.getTime() };
            pageMain.listen(FrameEvent.class, (w, e) -> {
                double time = GameTimer.getTime();
                if (time - lastTest[0] > 0.5) {
                    lastTest[0] = time;
                    updatePlayDisplay();
                }
            });
        }

        // Scroll bar
        pageMain.getWidget("scroll_bar").listen(DragBar.DraggedEvent.class, (w, evt) -> {
            DragBar vdb = w.getComponent(DragBar.class);
            ElementList list = pageMain.getWidget("area").getComponent(ElementList.class);
            list.setProgress((int) (vdb.getProgress() * list.getMaxProgress()));
        });

        // Play or pause button
        pageMain.getWidget("pop").listen(LeftClickEvent.class, (w, e) -> {
            PlayInfo current = currentPlaying();
            if (current != null && !current.paused()) {
                backend.pauseCurrent();
                updatePlayDisplay();
            } else if (current != null) {
                backend.continueCurrent();
                updatePlayDisplay();
            } else {
                Media last = backend.lastPlayed();
                if (last != null) {
                    backend.play(last);
                    updatePlayDisplay();
                } else if (!allInstalled.isEmpty()) {
                    backend.play(allInstalled.get(0));
                    updatePlayDisplay();
                }
            }

            updatePlayDisplay();
        });

        // Stop button
        pageMain.getWidget("stop").listen(LeftClickEvent.class, (w, e) -> {
            backend.stopCurrent();
            updatePlayDisplay();
        });

        // Volume editing
        pageMain.getWidget("volume_bar").getComponent(DragBar.class).setProgress(backend.getVolume());

        pageMain.getWidget("volume_bar").listen(DragBar.DraggedEvent.class, (w, evt) -> {
            DragBar bar = w.getComponent(DragBar.class);
            backend.setVolume(bar.getProgress());
        });

        getGui().addWidget("main", pageMain);

        updatePlayDisplay();
    }

    void wrapEdit(Widget button, Widget box, Consumer<String> callback) {
        button.transform.doesDraw = true;

        DrawTexture dt = new DrawTexture((Identifier) null).setColor(Colors.monoBlend(.4f, 0));
        box.addComponent(dt);

        TextBox textBox = box.getComponent(TextBox.class);

        boolean[] canEdit = { false };
        button.listen(LeftClickEvent.class, (w, e) -> {
            if (!canEdit[0]) {
                canEdit[0] = true;
                dt.color.setAlpha(Colors.f2i(.2f));
                textBox.allowEdit = true;
                box.gainFocus();
                box.transform.doesListenKey = true;
            }
        });

        Runnable confirmHandler = () -> {
            if (canEdit[0]) {
                canEdit[0] = false;
                textBox.allowEdit = false;
                box.transform.doesListenKey = false;
                dt.color.setAlpha(0);
                callback.accept(textBox.content);
            }
        };

        box.listen(ConfirmInputEvent.class, (w, e) -> confirmHandler.run());
        box.listen(LostFocusEvent.class, (w, e) -> confirmHandler.run());
    }

    /**
     * Fetches current playing info and updates it to all GUI elements.
     */
    void updatePlayDisplay() {
        TextBox playTimeText = pageMain.getWidget("play_time").getComponent(TextBox.class);
        ProgressBar progress = pageMain.getWidget("progress").getComponent(ProgressBar.class);
        TextBox title = pageMain.getWidget("title").getComponent(TextBox.class);
        DrawTexture popTexture = pageMain.getWidget("pop").getComponent(DrawTexture.class);

        PlayInfo a = currentPlaying();
        if (a != null) {
            playTimeText.setContent(a.displayTime());
            progress.progress = a.time() / a.media().lengthSecs;
            title.setContent(a.media().name());
            popTexture.setTex(a.paused() ? T_PLAY : T_PAUSE);
        } else {
            playTimeText.setContent("00:00");
            progress.progress = 0;
            title.setContent("");
            popTexture.setTex(T_PLAY);
        }
    }

    PlayInfo currentPlaying() {
        return backend.currentPlaying();
    }

    PlayerEntity thePlayer() {
        return MinecraftClient.getInstance().player;
    }

    /** doesGuiPauseGame of 1.12 */
    @Override
    public boolean shouldPause() {
        return false;
    }

}
