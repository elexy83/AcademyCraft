package cn.lambdalib2.util;

import cn.lambdalib2.render.legacy.GL11;

final class ColorsClient {
    private ColorsClient() {}

    /** glColor4ub(color) with the emulated fixed-function color state. */
    static void bindToGL(Color color) {
        GL11.glColor4ub(color.getRedByte(), color.getGreenByte(), color.getBlueByte(), color.getAlphaByte());
    }
}
