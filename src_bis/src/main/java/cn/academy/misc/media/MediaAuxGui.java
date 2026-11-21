package cn.academy.misc.media;

import cn.academy.Resources;
import cn.academy.client.auxgui.ACHud;
import cn.academy.misc.media.MediaBackend.PlayInfo;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.ProgressBar;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.util.GameTimer;

/**
 * object MediaAuxGui of MediaGui.scala: the media player's element of the HUD (client only).
 */
public final class MediaAuxGui {

    private MediaAuxGui() {}

    /** @StateEventCallback init(FMLInitializationEvent) */
    public static void init() {
        Widget base = CGUIDocument.read(Resources.getGui("media_player_aux")).getWidget("base");

        ACHud.instance.addElement(base, () -> MediaBackend.get().currentPlaying() != null, "media", base.copy());

        ProgressBar progress = base.getWidget("progress").getComponent(ProgressBar.class);
        TextBox title = base.getWidget("title").getComponent(TextBox.class);
        TextBox timetext = base.getWidget("time").getComponent(TextBox.class);

        double[] lastTest = { GameTimer.getTime() };
        base.listen(FrameEvent.class, (w, e) -> {
            double time = GameTimer.getTime();
            if (time - lastTest[0] > 0.5) {
                lastTest[0] = time;

                MediaBackend backend = MediaBackend.get();
                PlayInfo a = backend.currentPlaying();
                if (a != null) {
                    progress.progress = a.time() / a.media().lengthSecs;
                    title.setContent(a.media().name());
                    timetext.setContent(a.displayTime());
                } else {
                    progress.progress = 0;
                    title.setContent("");
                    timetext.setContent("");
                }
            }
        });
    }

}
