package cn.lambdalib2.render.mc;

/**
 * Forge's Entity#shouldRenderInPass (1.12): entities were rendered in pass 0 (with the other entities) and/or pass 1
 * (after the translucent terrain, with blending and without depth writes). Entities that don't implement this
 * interface render in pass 0 only, like Forge's default.
 * Used by {@link LegacyEntityRender}.
 */
public interface IRenderPass {

    boolean shouldRenderInPass(int pass);

}
