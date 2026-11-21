package cn.academy;

import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * Resources dispatcher.
 * (Client-only helpers of the original - models, fonts, text boxes, mipmap preloading - live in
 * {@link cn.academy.client.ClientResources}.)
 * @author WeathFolD
 */
public class Resources {

    // PUBLICLY USED RESOURCES

    public static Identifier
        TEX_COIN_FRONT = res("textures/items/coin_front.png"),
        TEX_COIN_BACK = res("textures/items/coin_back.png");

    public static Identifier
        TEX_EMPTY = getTexture("null");

    public static Identifier
        TEX_GLOW_LINE = getTexture("effects/glow_line");

    public static Identifier
        ARC_SMALL[] = getEffectSeq("arcs", 10);

    /**
     * @return A resources with path `loc` located in `academy` namespace.
     */
    public static Identifier res(String loc) {
        return Identifier.of("academy", loc);
    }

    public static SoundEvent soundExternal(String loc) {
        return SoundEvent.of(Identifier.of(loc));
    }

    public static SoundEvent sound(String loc) {
        return SoundEvent.of(res(loc));
    }

    public static Identifier getTexture(String loc) {
        return res("textures/" + loc + ".png");
    }

    public static Identifier getShader(String loc) {
        return res("shaders/" + loc);
    }

    public static Identifier getGui(String loc) {
        return res("guis/" + loc + ".xml");
    }

    public static Identifier[] getTextureSeq(String loc, int n) {
        Identifier[] ret = new Identifier[n];
        for (int i = 0; i < n; ++i)
            ret[i] = getTexture(loc + i);
        return ret;
    }

    public static Identifier[] getEffectSeq(String effectName, int n) {
        Identifier[] layers = new Identifier[n];
        String baseName = "academy:textures/effects/" + effectName + "/";
        for (int i = 0; i < n; ++i) {
            layers[i] = Identifier.of(baseName + i + ".png");
        }
        return layers;
    }

    public static Identifier[] getRayTextures(String name) {
        Identifier r1 = Identifier.of("academy:textures/effects/" + name + "/blend_in.png");
        Identifier r2 = Identifier.of("academy:textures/effects/" + name + "/tile.png");
        Identifier r3 = Identifier.of("academy:textures/effects/" + name + "/blend_out.png");
        return new Identifier[] { r1, r2, r3 };
    }

    // ---- Client-only resources (delegated to ClientResources, like the original) ----

    public static cn.lambdalib2.render.obj.ObjLegacyRender getModel(String mdlName) {
        return cn.academy.client.ClientResources.getModel(mdlName);
    }

    /**
     * Get the resource location for the texture path specified, and preload it in the MC texture manager with
     * generated mipmap. (client only)
     */
    public static Identifier preloadMipmapTexture(String loc) {
        return cn.academy.client.ClientResources.preloadMipmapTexture(loc);
    }

    public static Identifier preloadTexture(String loc) {
        return cn.academy.client.ClientResources.preloadTexture(loc);
    }

    public static cn.lambdalib2.render.font.IFont font() {
        return cn.academy.client.ClientResources.font();
    }

    public static cn.lambdalib2.render.font.IFont fontBold() {
        return cn.academy.client.ClientResources.fontBold();
    }

    public static cn.lambdalib2.render.font.IFont fontItalic() {
        return cn.academy.client.ClientResources.fontItalic();
    }

    /**
     * @return A text box with AcademyCraft's mod font.
     */
    public static cn.lambdalib2.cgui.component.TextBox newTextBox() {
        return cn.academy.client.ClientResources.newTextBox();
    }

    public static cn.lambdalib2.cgui.component.TextBox newTextBox(cn.lambdalib2.render.font.IFont.FontOption option) {
        return cn.academy.client.ClientResources.newTextBox(option);
    }

}
