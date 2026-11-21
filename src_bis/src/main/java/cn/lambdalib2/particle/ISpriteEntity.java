package cn.lambdalib2.particle;

import cn.lambdalib2.util.Side;

/**
 * @author WeAthFolD
 */
public interface ISpriteEntity {

    /**
     * Called each rendering frame before rendering to update the sprite's state
     */
        void updateSprite(Sprite s);

    boolean needViewOptimize();

}
