package cn.academy.client;

import cn.academy.AcademyCraft;
import cn.academy.Resources;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.config.Configuration;
import cn.lambdalib2.render.font.Fonts;
import cn.lambdalib2.render.font.IFont;
import cn.lambdalib2.render.font.TrueTypeFont;
import cn.lambdalib2.render.obj.ObjLegacyRender;
import cn.lambdalib2.render.obj.ObjParser;
import cn.lambdalib2.util.ResourceUtils;
import com.google.common.base.Throwables;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.ResourceTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL11.*;

/**
 * A delegation for client resources loading. Should not refer to explicitly.
 * @see Resources
 */
public class ClientResources {

    private static boolean fontsInit = false;
    private static TrueTypeFont font, fontBold, fontItalic;

    private static final Map<Identifier, ObjLegacyRender> cachedModels = new HashMap<>();

    public static IFont font() {
        checkFontInit();
        return font;
    }

    public static IFont fontBold() {
        checkFontInit();
        return fontBold;
    }

    public static IFont fontItalic() {
        checkFontInit();
        return fontItalic;
    }

    public static Identifier preloadMipmapTexture(String loc) {
        TextureManager texManager = MinecraftClient.getInstance().getTextureManager();
        Identifier ret = Resources.getTexture(loc);
        AbstractTexture loadedTexture = texManager.getOrDefault(ret, null);
        if (loadedTexture == null) {
            try {
                BufferedImage buffer = ImageIO.read(ResourceUtils.getResourceStream(ret));

                AbstractTexture texture = new AbstractTexture() {
                    @Override
                    public void load(ResourceManager manager) {}
                };

                final int textureID = texture.getGlId();
                int width = buffer.getWidth(), height = buffer.getHeight();
                int[] data = new int[width * height];
                buffer.getRGB(0, 0, width, height, data, 0, width);
                IntBuffer buffer1 = BufferUtils.createIntBuffer(data.length);
                buffer1.put(data).flip();
                RenderSystem.bindTexture(textureID);
                glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
                glPixelStorei(GL_UNPACK_SKIP_PIXELS, 0);
                glPixelStorei(GL_UNPACK_SKIP_ROWS, 0);
                glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, width, height, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer1);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
                // GL_CLAMP isn't available in core profile
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL30.glGenerateMipmap(GL_TEXTURE_2D);
                RenderSystem.bindTexture(0);

                texManager.registerTexture(ret, texture);
            } catch (Exception ex) {
                Throwables.propagate(ex);
            }
        }
        return ret;
    }

    public static Identifier preloadTexture(String loc) {
        Identifier ret = Resources.getTexture(loc);
        TextureManager texManager = MinecraftClient.getInstance().getTextureManager();
        AbstractTexture loadedTexture = texManager.getOrDefault(ret, null);
        if (loadedTexture == null) {
            texManager.registerTexture(ret, new ResourceTexture(ret));
        }
        return ret;
    }

    public static TextBox newTextBox() {
        TextBox ret = new TextBox();
        ret.font = font();
        return ret;
    }

    public static TextBox newTextBox(IFont.FontOption option) {
        TextBox ret = new TextBox(option);
        ret.font = font();
        return ret;
    }

    public static ObjLegacyRender getModel(String mdlName) {
        return cachedModels.computeIfAbsent(
            Identifier.of("academy", "models/" + mdlName + ".obj"),
            (loc) -> new ObjLegacyRender(ObjParser.parse(loc))
        );
    }

    private static void checkFontInit() {
        if (!fontsInit) {
            fontsInit = true;

            Configuration config = AcademyCraft.config;
            String userSpecified = config.get("gui", "font", "Microsoft YaHei",
                    "The font to be used. If not found in the system, default fonts will be used.").getString();

            font = TrueTypeFont.withFallback(
                Font.PLAIN, 24, userSpecified,
                "微软雅黑",
                "Microsoft YaHei",
                "SimHei",
                "Adobe Heiti Std R"
            );
            fontBold = new TrueTypeFont(font.font.deriveFont(Font.BOLD));
            fontItalic = new TrueTypeFont(font.font.deriveFont(Font.ITALIC));
        }
    }

    /**
     * FMLPreInitializationEvent callback of the original. Called once the client has started (needs a GL context).
     */
    public static void __preInit() {
        checkFontInit();
        Fonts.register("AC_Normal", font());
        Fonts.register("AC_Bold", fontBold());
        Fonts.register("AC_Italic", fontItalic());
    }

}
