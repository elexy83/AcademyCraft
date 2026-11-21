package cn.lambdalib2.util;

import net.minecraft.util.Identifier;

import java.io.InputStream;

/**
 * Port of LambdaLib2 ResourceUtils: reads a resource packaged in the mod jar (classpath).
 */
public class ResourceUtils {

    public static InputStream getResourceStream(Identifier res) {
        try {
            return Debug.assertNotNull(
                ResourceUtils.class.getResourceAsStream(resToPath(res)), () -> "Can't find resource " + res.toString()
            );
        } catch (Exception e) {
            throw new RuntimeException("Invalid resource " + res, e);
        }
    }

    public static InputStream getResourceStreamNullable(Identifier res) {
        return ResourceUtils.class.getResourceAsStream(resToPath(res));
    }

    private static String resToPath(Identifier res) {
        String domain = res.getNamespace(), path = res.getPath();
        return "/assets/" + domain + "/" + path;
    }

}
