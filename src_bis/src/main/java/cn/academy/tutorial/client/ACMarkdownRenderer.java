package cn.academy.tutorial.client;

import cn.academy.AcademyCraft;
import cn.academy.tutorial.TutorialData;
import cn.academy.util.LocalHelper;
import cn.lambdalib2.config.Configuration;
import cn.lambdalib2.input.KeyManager;
import cn.lambdalib2.util.SideUtils;
import cn.lambdalib2.util.markdown.GLMarkdownRenderer;
import cn.lambdalib2.util.markdown.MarkdownParser;

import java.util.Collections;
import java.util.Map;

/**
 * This class renderers markdown with keyid display support.
 * <p>
 * Port of ACMarkdownRenderer.scala.
 */
public class ACMarkdownRenderer extends GLMarkdownRenderer {

    private final LocalHelper tutLocal = LocalHelper.at("ac.tutorial");

    @Override
    public void onTag(String name, Map<String, String> attr) {
        super.onTag(name, attr);

        if (name.equals("key")) {
            String keyid = require(attr, "id");
            Configuration cfg = AcademyCraft.config;
            if (cfg.hasKey("keys", keyid)) {
                render(KeyManager.getKeyName(cfg.get("keys", keyid, -1).getInt()));
            } else {
                render("???");
            }
        }

        if (name.equals("misakaname")) {
            String misaka = tutLocal.getFormatted("misaka",
                TutorialData.get(SideUtils.getThePlayer()).getMisakaID());
            onTextContent(misaka, Collections.singleton(new MarkdownParser.Strong()));
        }
    }

    private void render(String keyName) {
        onTextContent(keyName, Collections.singleton(new MarkdownParser.Reference()));
    }

}
