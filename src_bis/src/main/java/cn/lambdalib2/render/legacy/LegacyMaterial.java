package cn.lambdalib2.render.legacy;

import cn.lambdalib2.util.Colors;
import net.minecraft.util.Identifier;
import cn.lambdalib2.util.Color;

/**
 * @author WeAthFolD
 *
 */
public abstract class LegacyMaterial {
    
    public Identifier mainTexture;
    public Color color = Colors.white();

    public abstract void onRenderStage(RenderStage stage);
    
    public LegacyMaterial setTexture(Identifier tex) {
        mainTexture = tex;
        return this;
    }
    
}
