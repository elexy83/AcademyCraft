package cn.academy.terminal;

import cn.academy.Resources;
import cn.lambdalib2.util.I18n;
import net.minecraft.util.Identifier;
import cn.lambdalib2.util.Side;

/**
 */
public abstract class App {

    int appid;
    private final String name;
    protected Identifier icon;

    private boolean preInstalled = false;

    public App(String _name) {
        name = _name;
        icon = getTexture("icon");
    }

    protected Identifier getTexture(String texname) {
        return Resources.getTexture("guis/apps/" + name + "/" + texname);
    }

    private String localKey(String key) {
        return "ac.app." + name + "." + key;
    }

    protected String local(String key) {
        return I18n.format(localKey(key));
    }

        public Identifier getIcon() {
        return icon;
    }

    public App setPreInstalled() {
        preInstalled = true;
        return this;
    }

    public int getID() {
        return appid;
    }

    public String getName() {
        return name;
    }

    public String getDisplayName() {
        return local("name");
    }

    public String getDisplayKey() {
        return localKey("name");
    }

    public final boolean isPreInstalled() {
        return preInstalled;
    }

        public abstract AppEnvironment createEnvironment();

}