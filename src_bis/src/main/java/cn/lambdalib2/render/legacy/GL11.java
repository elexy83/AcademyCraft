package cn.lambdalib2.render.legacy;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Emulation of the legacy (immediate mode / fixed function) OpenGL 1.1 API on top of 1.21 rendering, so that the
 * original LambdaLib2 / AcademyCraft rendering code can be ported almost unchanged (client only).
 * <p>
 * - The modelview matrix is a {@link MatrixStack}. The base matrix is the one of the current rendering context
 *   ({@link #pushContext(MatrixStack)}: HUD DrawContext matrices, entity/tile renderer matrices...).
 * - glBegin/glVertex/glEnd write into the vanilla Tessellator and draw with the position(+texture)+color shader.
 * - glColor sets the color of the following vertices (fixed function color state).
 * - Texture binding goes through {@link #bindTexture(net.minecraft.util.Identifier)} (RenderUtils.loadTexture).
 * - The fixed function lighting (GL_LIGHTING with RenderHelper's standard lights and the normals), the lightmap of
 *   texture unit 1 and GL_FOG are emulated by {@link LegacyFixedShader} ({@link #beginWorldRender(int, int)} gives the
 *   1.12 state of the world's entities / tile entities).
 * - The alpha test (GL_ALPHA_TEST / glAlphaFunc) applies to the fixed function draws and, like OpenGL's per fragment
 *   operation, to the output of the legacy programs (see LegacyShaderProgram#upgradeSource). Each top level context
 *   starts with Minecraft's state: enabled, GL_GREATER 0.1.
 */
public final class GL11 {

    private GL11() {}

    // ---- Constants (same values as LWJGL's org.lwjgl.opengl.GL11) ----
    public static final int
        GL_POINTS = 0x0, GL_LINES = 0x1, GL_LINE_LOOP = 0x2, GL_LINE_STRIP = 0x3,
        GL_TRIANGLES = 0x4, GL_TRIANGLE_STRIP = 0x5, GL_TRIANGLE_FAN = 0x6,
        GL_QUADS = 0x7, GL_QUAD_STRIP = 0x8, GL_POLYGON = 0x9;

    public static final int
        GL_ALPHA_TEST = 0x0BC0, GL_BLEND = 0x0BE2, GL_CULL_FACE = 0x0B44, GL_DEPTH_TEST = 0x0B71,
        GL_TEXTURE_2D = 0x0DE1, GL_LIGHTING = 0x0B50, GL_FOG = 0x0B60, GL_LIGHT0 = 0x4000, GL_LIGHT1 = 0x4001,
        GL_COLOR_MATERIAL = 0x0B57, GL_NORMALIZE = 0x0BA1, GL_LINE_SMOOTH = 0x0B20, GL_POLYGON_OFFSET_FILL = 0x8037,
        GL_STENCIL_TEST = 0x0B90, GL_SCISSOR_TEST = 0x0C11, GL_RESCALE_NORMAL = 0x803A;

    public static final int
        GL_ZERO = 0, GL_ONE = 1,
        GL_SRC_COLOR = 0x0300, GL_ONE_MINUS_SRC_COLOR = 0x0301,
        GL_SRC_ALPHA = 0x0302, GL_ONE_MINUS_SRC_ALPHA = 0x0303,
        GL_DST_ALPHA = 0x0304, GL_ONE_MINUS_DST_ALPHA = 0x0305,
        GL_DST_COLOR = 0x0306, GL_ONE_MINUS_DST_COLOR = 0x0307;

    public static final int
        GL_NEVER = 0x0200, GL_LESS = 0x0201, GL_EQUAL = 0x0202, GL_LEQUAL = 0x0203,
        GL_GREATER = 0x0204, GL_NOTEQUAL = 0x0205, GL_GEQUAL = 0x0206, GL_ALWAYS = 0x0207;

    public static final int GL_FLAT = 0x1D00, GL_SMOOTH = 0x1D01;
    public static final int GL_FRONT = 0x0404, GL_BACK = 0x0405, GL_FRONT_AND_BACK = 0x0408;
    public static final int GL_MODELVIEW = 0x1700, GL_PROJECTION = 0x1701, GL_TEXTURE = 0x1702;
    public static final int GL_TEXTURE_WIDTH = 0x1000, GL_TEXTURE_HEIGHT = 0x1001;
    public static final int GL_TEXTURE_BINDING_2D = 0x8069;
    public static final int GL_ALPHA_TEST_FUNC = 0x0BC1, GL_ALPHA_TEST_REF = 0x0BC2;
    public static final int GL_NO_ERROR = 0;

    public static int glGetError() {
        return GlStateManager._getError();
    }

    // ---- Matrix state ----

    private static final Deque<MatrixStack> contexts = new ArrayDeque<>();
    private static MatrixStack current = new MatrixStack();

    /**
     * Begins a rendering context whose base modelview matrix is {@code base}. Must be balanced with
     * {@link #popContext()}.
     */
    public static void pushContext(MatrixStack base) {
        if (contexts.isEmpty()) {
            // A top level context (an entity / tile entity / item render, a HUD or screen frame): Minecraft's state
            resetAlphaTest();
        }
        contexts.push(current);
        current = base;
    }

    public static void popContext() {
        current = contexts.isEmpty() ? new MatrixStack() : contexts.pop();
        if (contexts.isEmpty()) {
            resetAlphaTest();
        }
    }

    public static MatrixStack getMatrices() {
        return current;
    }

    public static Matrix4f getModelView() {
        return current.peek().getPositionMatrix();
    }

    public static void glPushMatrix() {
        if (record(() -> glPushMatrix())) return;
        if (matrixMode == GL_PROJECTION) {
            projectionStack.push(new Matrix4f(RenderSystem.getProjectionMatrix()));
            sorterStack.push(RenderSystem.getVertexSorting());
            return;
        }
        current.push();
    }

    public static void glPopMatrix() {
        if (record(() -> glPopMatrix())) return;
        if (matrixMode == GL_PROJECTION) {
            RenderSystem.setProjectionMatrix(projectionStack.pop(), sorterStack.pop());
            return;
        }
        current.pop();
    }

    public static void glTranslated(double x, double y, double z) {
        if (record(() -> glTranslated(x, y, z))) return;
        if (matrixMode == GL_PROJECTION) {
            multProjection(new Matrix4f().translation((float) x, (float) y, (float) z));
            return;
        }
        current.translate(x, y, z);
    }

    public static void glTranslatef(float x, float y, float z) {
        glTranslated(x, y, z);
    }

    public static void glScaled(double x, double y, double z) {
        if (record(() -> glScaled(x, y, z))) return;
        if (matrixMode == GL_PROJECTION) {
            multProjection(new Matrix4f().scaling((float) x, (float) y, (float) z));
            return;
        }
        current.scale((float) x, (float) y, (float) z);
    }

    public static void glScalef(float x, float y, float z) {
        glScaled(x, y, z);
    }

    public static void glRotatef(float angle, float x, float y, float z) {
        if (record(() -> glRotatef(angle, x, y, z))) return;
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len < 1e-6f) return;
        Quaternionf rotation = new Quaternionf().rotationAxis((float) Math.toRadians(angle), x / len, y / len, z / len);
        if (matrixMode == GL_PROJECTION) {
            multProjection(new Matrix4f().rotation(rotation));
            return;
        }
        current.multiply(rotation);
    }

    public static void glRotated(double angle, double x, double y, double z) {
        glRotatef((float) angle, (float) x, (float) y, (float) z);
    }

    /** glMultMatrix with a column-major float[16]. */
    public static void glMultMatrix(Matrix4f mat) {
        if (matrixMode == GL_PROJECTION) {
            multProjection(mat);
            return;
        }
        current.multiplyPositionMatrix(mat);
    }

    /**
     * GL_PROJECTION: the projection becomes the identity. GL_MODELVIEW: the whole 1.12 modelview becomes the identity;
     * 1.21's shaders also apply RenderSystem's modelview matrix (e.g. the GUI's z translation), which the emulated stack
     * undoes.
     */
    public static void glLoadIdentity() {
        if (matrixMode == GL_PROJECTION) {
            RenderSystem.setProjectionMatrix(new Matrix4f(), RenderSystem.getVertexSorting());
            return;
        }
        current.loadIdentity();
        current.peek().getPositionMatrix().set(new Matrix4f(RenderSystem.getModelViewMatrix()).invert());
        current.peek().getNormalMatrix().set(new Matrix3f(current.peek().getPositionMatrix()).invert().transpose());
    }

    // ---- Matrix modes: the modelview is the emulated stack, the projection is RenderSystem's ----

    private static int matrixMode = GL_MODELVIEW;
    private static final Deque<Matrix4f> projectionStack = new ArrayDeque<>();
    private static final Deque<VertexSorter> sorterStack = new ArrayDeque<>();

    public static void glMatrixMode(int mode) {
        matrixMode = mode == GL_PROJECTION ? GL_PROJECTION : GL_MODELVIEW;
    }

    /** Multiplies the projection matrix (GL_PROJECTION mode). */
    private static void multProjection(Matrix4f m) {
        RenderSystem.setProjectionMatrix(new Matrix4f(RenderSystem.getProjectionMatrix()).mul(m),
                RenderSystem.getVertexSorting());
    }

    // ---- Color state ----

    private static float cr = 1, cg = 1, cb = 1, ca = 1;

    /**
     * The vertex color is clamped to [0, 1] like OpenGL's (GL_CLAMP_VERTEX_COLOR): otherwise an out of range value
     * would wrap around when written as a byte (e.g. a fading alpha below 0 would show again).
     */
    public static void glColor4f(float r, float g, float b, float a) {
        if (record(() -> glColor4f(r, g, b, a))) return;
        cr = clamp01(r);
        cg = clamp01(g);
        cb = clamp01(b);
        ca = clamp01(a);
    }

    private static float clamp01(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    public static void glColor4d(double r, double g, double b, double a) {
        glColor4f((float) r, (float) g, (float) b, (float) a);
    }

    public static void glColor3f(float r, float g, float b) {
        glColor4f(r, g, b, 1);
    }

    public static void glColor3d(double r, double g, double b) {
        glColor4f((float) r, (float) g, (float) b, 1);
    }

    public static void glColor4ub(byte r, byte g, byte b, byte a) {
        glColor4f((r & 0xFF) / 255f, (g & 0xFF) / 255f, (b & 0xFF) / 255f, (a & 0xFF) / 255f);
    }

    public static float[] getColor() {
        return new float[] { cr, cg, cb, ca };
    }

    // ---- Capabilities ----

    private static boolean texture2D = true;
    private static boolean blend = false;

    public static void glEnable(int cap) {
        if (record(() -> glEnable(cap))) return;
        setCap(cap, true);
    }

    public static void glDisable(int cap) {
        if (record(() -> glDisable(cap))) return;
        setCap(cap, false);
    }

    /**
     * Establishes the GL state that 1.12 had when entities, tile entities and items were rendered in the world: depth
     * test (LEQUAL) with depth writes, back face culling, no blending, 2D texturing and a white color.
     * 1.21's render layers leave the depth test disabled between their draws, so legacy renderers that draw
     * immediately need this (otherwise their geometry would show through blocks). Must be followed by
     * {@link #endLegacyRender()}.
     */
    public static void beginLegacyRender() {
        beginLegacyRender(0);
    }

    /**
     * Same as {@link #beginLegacyRender()} for the given Forge render pass. Pass 1 (after the translucent terrain)
     * had blending enabled (SRC_ALPHA, ONE_MINUS_SRC_ALPHA) and depth writes disabled.
     */
    public static void beginLegacyRender(int pass) {
        resetFixedFunction();
        texture2D = true;
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL_LEQUAL);
        RenderSystem.enableCull();
        cr = cg = cb = ca = 1f;
        if (pass == 1) {
            setCap(GL_BLEND, true);
            RenderSystem.blendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ZERO);
            RenderSystem.depthMask(false);
        } else {
            setCap(GL_BLEND, false);
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
        }
    }

    /**
     * {@link #beginLegacyRender(int)} with the 1.12 state of the world rendering (RenderGlobal#renderEntities,
     * TileEntityRendererDispatcher#render): RenderHelper.enableStandardItemLighting() (set with the camera transform:
     * the world's light directions, the emulated stack having the world's axes), EntityRenderer#enableLightmap with the
     * light of the entity / tile entity (RenderManager#renderEntityStatic, TileEntityRendererDispatcher), and the
     * world's fog (EntityRenderer#setupFog).
     *
     * @param packedLight the combined light (block light * 16 | sky light * 16 << 16), as 1.12's getCombinedLight
     */
    public static void beginWorldRender(int pass, int packedLight) {
        beginLegacyRender(pass);
        light0 = STANDARD_LIGHT0;
        light1 = STANDARD_LIGHT1;
        lighting = true;
        lightmap = true;
        lightmapU = packedLight & 0xFFFF;
        lightmapV = (packedLight >>> 16) & 0xFFFF;
        fog = true;
    }

    /** Brings back the state 1.21's render layers expect between their draws (see {@link #beginLegacyRender()}). */
    public static void endLegacyRender() {
        resetFixedFunction();
        texture2D = true;
        setCap(GL_BLEND, false);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthFunc(GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        org.lwjgl.opengl.GL11.glCullFace(GL_BACK);
        RenderSystem.disablePolygonOffset();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        cr = cg = cb = ca = 1f;
    }

    public static boolean glIsEnabled(int cap) {
        switch (cap) {
            case GL_TEXTURE_2D:
                return texture2D;
            case GL_BLEND:
                return blend;
            case GL_LIGHTING:
                return lighting;
            case GL_FOG:
                return fog;
            case GL_ALPHA_TEST:
                return alphaTest;
            default:
                return false;
        }
    }

    private static void setCap(int cap, boolean state) {
        switch (cap) {
            case GL_TEXTURE_2D:
                texture2D = state;
                break;
            case GL_BLEND:
                blend = state;
                if (state) RenderSystem.enableBlend();
                else RenderSystem.disableBlend();
                break;
            case GL_DEPTH_TEST:
                if (state) RenderSystem.enableDepthTest();
                else RenderSystem.disableDepthTest();
                break;
            case GL_CULL_FACE:
                if (state) RenderSystem.enableCull();
                else RenderSystem.disableCull();
                break;
            case GL_POLYGON_OFFSET_FILL:
                if (state) RenderSystem.enablePolygonOffset();
                else RenderSystem.disablePolygonOffset();
                break;
            case GL_SCISSOR_TEST:
                if (!state) RenderSystem.disableScissor();
                break;
            case GL_LIGHTING:
                lighting = state;
                break;
            case GL_FOG:
                fog = state;
                break;
            case GL_ALPHA_TEST:
                alphaTest = state;
                break;
            default:
                // GL_LIGHT*, GL_COLOR_MATERIAL...: not emulated
                break;
        }
    }

    public static void glBlendFunc(int sfactor, int dfactor) {
        RenderSystem.blendFunc(sfactor, dfactor);
    }

    public static void glDepthMask(boolean flag) {
        RenderSystem.depthMask(flag);
    }

    public static void glColorMask(boolean red, boolean green, boolean blue, boolean alpha) {
        RenderSystem.colorMask(red, green, blue, alpha);
    }

    public static void glDepthFunc(int func) {
        RenderSystem.depthFunc(func);
    }

    public static void glAlphaFunc(int func, float ref) {
        if (record(() -> glAlphaFunc(func, ref))) return;
        alphaFunc = func;
        alphaRef = ref < 0 ? 0 : (ref > 1 ? 1 : ref); // clamped like OpenGL's reference value
    }

    // ---- Alpha test ----

    private static boolean alphaTest = true;
    private static int alphaFunc = GL_GREATER;
    private static float alphaRef = 0.1f;

    /** Minecraft's alpha test state (Minecraft#startGame: enableAlpha, alphaFunc(GL_GREATER, 0.1)). */
    private static void resetAlphaTest() {
        alphaTest = true;
        alphaFunc = GL_GREATER;
        alphaRef = 0.1f;
    }

    /** The alpha function given to the shaders: the GL function, 0 when the test is disabled. */
    static int effectiveAlphaFunc() {
        return alphaTest ? alphaFunc : 0;
    }

    static float alphaRef() {
        return alphaRef;
    }

    public static void glShadeModel(int mode) {
        // Always smooth in core profile.
    }

    public static void glLineWidth(float width) {
        RenderSystem.lineWidth(width);
    }

    /** The culled face (GL_BACK by default; restored by {@link #endLegacyRender()}). */
    public static void glCullFace(int mode) {
        org.lwjgl.opengl.GL11.glCullFace(mode);
    }

    public static void glPolygonOffset(float factor, float units) {
        RenderSystem.polygonOffset(factor, units);
    }

    /** The current normal (used by GL_LIGHTING). */
    public static void glNormal3f(float x, float y, float z) {
        if (record(() -> glNormal3f(x, y, z))) return;
        normalX = x;
        normalY = y;
        normalZ = z;
        normalSet = true;
    }

    public static void glNormal3d(double x, double y, double z) {
        glNormal3f((float) x, (float) y, (float) z);
    }

    // ---- Fixed function lighting, lightmap and fog of 1.12 (see LegacyFixedShader) ----

    /** The light directions of RenderHelper#enableStandardItemLighting (LIGHT0_POS / LIGHT1_POS). */
    public static final Vector3f
        STANDARD_LIGHT0 = new Vector3f(0.2f, 1.0f, -0.7f).normalize(),
        STANDARD_LIGHT1 = new Vector3f(-0.2f, 1.0f, 0.7f).normalize();

    private static boolean lighting = false;
    private static boolean fog = false;
    /** Texture unit 1 (EntityRenderer#enableLightmap / disableLightmap). */
    private static boolean lightmap = false;
    private static float lightmapU = 240, lightmapV = 240;
    /** The two light directions in the space of the emulated stack (null: never set up in this context). */
    private static Vector3f light0 = null, light1 = null;
    private static float normalX = 0, normalY = 0, normalZ = 1;
    /**
     * Whether the current normal was given in this context. 1.12's current normal was the one left by whatever was
     * drawn before (undefined after the vertex arrays of the models): geometry drawn without any normal isn't shaded.
     */
    private static boolean normalSet = false;

    private static void resetFixedFunction() {
        lighting = false;
        fog = false;
        lightmap = false;
        lightmapU = lightmapV = 240;
        light0 = light1 = null;
        normalX = normalY = 0;
        normalZ = 1;
        normalSet = false;
    }

    /** OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, u, v) of 1.12. */
    public static void setLightmapTextureCoords(float u, float v) {
        if (record(() -> setLightmapTextureCoords(u, v))) return;
        lightmapU = u;
        lightmapV = v;
    }

    /** EntityRenderer#enableLightmap of 1.12. */
    public static void enableLightmap() {
        lightmap = true;
    }

    /** EntityRenderer#disableLightmap of 1.12. */
    public static void disableLightmap() {
        lightmap = false;
    }

    /**
     * RenderHelper#enableStandardItemLighting of 1.12: GL_LIGHTING with the two standard lights, which OpenGL
     * transformed by the modelview matrix current when they were set (here: into the space of the emulated stack,
     * the space of the emulated normals).
     */
    public static void enableStandardItemLighting() {
        Matrix3f m = new Matrix3f(getModelView());
        setStandardLights(m.transform(new Vector3f(STANDARD_LIGHT0)).normalize(),
            m.transform(new Vector3f(STANDARD_LIGHT1)).normalize());
        setCap(GL_LIGHTING, true);
    }

    /** RenderHelper#disableStandardItemLighting of 1.12. */
    public static void disableStandardItemLighting() {
        setCap(GL_LIGHTING, false);
    }

    /** Sets the two light directions (in the space of the emulated stack) used by GL_LIGHTING. */
    public static void setStandardLights(Vector3f l0, Vector3f l1) {
        light0 = l0;
        light1 = l1;
    }

    // ---- Textures ----

    private static final int MAX_UNITS = 12;
    private static int activeUnit = 0;
    private static final net.minecraft.util.Identifier[] boundTextures = new net.minecraft.util.Identifier[MAX_UNITS];
    private static final int[] boundGlIds = new int[MAX_UNITS];
    private static net.minecraft.util.Identifier boundTexture = null;

    static void setActiveTextureUnit(int unit) {
        activeUnit = unit;
    }

    /** Binds a texture on the active unit (Minecraft's TextureManager#bindTexture of 1.12). */
    public static void bindTexture(net.minecraft.util.Identifier texture) {
        int glId = net.minecraft.client.MinecraftClient.getInstance().getTextureManager().getTexture(texture).getGlId();
        if (activeUnit == 0) {
            boundTexture = texture;
        }
        if (activeUnit < MAX_UNITS) {
            boundTextures[activeUnit] = texture;
            boundGlIds[activeUnit] = glId;
            RenderSystem.setShaderTexture(activeUnit, texture);
        }
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + activeUnit);
        RenderSystem.bindTexture(glId);
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
    }

    /** glBindTexture(GL_TEXTURE_2D, id) with a raw GL id (used to restore saved bindings). */
    public static void glBindTexture(int target, int glId) {
        if (activeUnit < MAX_UNITS) {
            boundGlIds[activeUnit] = glId;
            boundTextures[activeUnit] = null;
            RenderSystem.setShaderTexture(activeUnit, glId);
        }
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + activeUnit);
        RenderSystem.bindTexture(glId);
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
    }

    /** glGetInteger(GL_TEXTURE_BINDING_2D) for the active unit. */
    public static int glGetInteger(int pname) {
        if (pname == GL_TEXTURE_BINDING_2D) {
            return activeUnit < MAX_UNITS ? boundGlIds[activeUnit] : 0;
        }
        if (pname == GL_ALPHA_TEST_FUNC) {
            return alphaFunc;
        }
        return org.lwjgl.opengl.GL11.glGetInteger(pname);
    }

    public static float glGetFloat(int pname) {
        if (pname == GL_ALPHA_TEST_REF) {
            return alphaRef;
        }
        return org.lwjgl.opengl.GL11.glGetFloat(pname);
    }

    public static String glGetString(int name) {
        return org.lwjgl.opengl.GL11.glGetString(name);
    }

    public static final int GL_VERSION = 0x1F02;

    public static net.minecraft.util.Identifier getBoundTexture() {
        return boundTexture;
    }

    // ---- Custom (legacy) shader programs ----

    private static int currentProgram = 0;

    static void setCurrentProgram(int program) {
        currentProgram = program;
    }

    public static int getCurrentProgram() {
        return currentProgram;
    }

    /** glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_WIDTH/HEIGHT) on the bound texture. */
    public static int glGetTexLevelParameteri(int target, int level, int pname) {
        if (boundTexture == null) return 1;
        int glId = net.minecraft.client.MinecraftClient.getInstance().getTextureManager().getTexture(boundTexture).getGlId();
        RenderSystem.bindTexture(glId);
        return GlStateManager._getTexLevelParameter(target, level, pname);
    }

    // ---- Display lists (recorded commands replayed by glCallList) ----

    public static final int GL_COMPILE = 0x1300, GL_COMPILE_AND_EXECUTE = 0x1301;

    private static final java.util.Map<Integer, java.util.List<Runnable>> displayLists = new java.util.HashMap<>();
    private static int nextListId = 1;
    private static java.util.List<Runnable> recording = null;
    private static boolean replaying = false;

    public static int glGenLists(int range) {
        int ret = nextListId;
        nextListId += range;
        return ret;
    }

    public static void glNewList(int list, int mode) {
        recording = new java.util.ArrayList<>();
        displayLists.put(list, recording);
    }

    public static void glEndList() {
        recording = null;
    }

    public static void glCallList(int list) {
        java.util.List<Runnable> ops = displayLists.get(list);
        if (ops == null) return;
        boolean prev = replaying;
        replaying = true;
        try {
            for (Runnable r : ops) r.run();
        } finally {
            replaying = prev;
        }
    }

    public static void glDeleteLists(int list, int range) {
        for (int i = list; i < list + range; ++i) displayLists.remove(i);
    }

    /** @return true if the call was recorded into the display list being compiled. */
    private static boolean record(Runnable op) {
        if (recording != null && !replaying) {
            recording.add(op);
            return true;
        }
        return false;
    }

    // ---- Immediate mode ----

    private static BufferBuilder building = null;
    private static int buildingMode;
    private static boolean buildingTextured;
    /** The draw goes through LegacyFixedShader (lighting, lightmap or fog). */
    private static boolean buildingFixed;
    private static double tu, tv;
    private static int vertexCount;
    private static double firstX, firstY, firstZ, firstU, firstV;
    private static float firstR, firstG, firstB, firstA;
    private static float firstNX, firstNY, firstNZ;

    public static void glBegin(int mode) {
        if (record(() -> glBegin(mode))) return;
        if (building != null) {
            throw new IllegalStateException("glBegin called twice");
        }
        buildingMode = mode;
        // Custom programs are linked with the POSITION_TEXTURE_COLOR attribute layout
        buildingTextured = texture2D || currentProgram != 0;
        buildingFixed = currentProgram == 0 && LegacyFixedShader.available();
        VertexFormat.DrawMode drawMode = switch (mode) {
            case GL_LINES -> VertexFormat.DrawMode.DEBUG_LINES;
            case GL_LINE_STRIP, GL_LINE_LOOP -> VertexFormat.DrawMode.DEBUG_LINE_STRIP;
            case GL_TRIANGLES -> VertexFormat.DrawMode.TRIANGLES;
            case GL_TRIANGLE_STRIP, GL_QUAD_STRIP -> VertexFormat.DrawMode.TRIANGLE_STRIP;
            case GL_TRIANGLE_FAN, GL_POLYGON -> VertexFormat.DrawMode.TRIANGLE_FAN;
            default -> VertexFormat.DrawMode.QUADS;
        };
        building = net.minecraft.client.render.Tessellator.getInstance().begin(drawMode,
                buildingFixed ? VertexFormats.POSITION_TEXTURE_COLOR_NORMAL :
                (buildingTextured ? VertexFormats.POSITION_TEXTURE_COLOR : VertexFormats.POSITION_COLOR));
        vertexCount = 0;
    }

    public static void glTexCoord2d(double u, double v) {
        if (record(() -> glTexCoord2d(u, v))) return;
        tu = u;
        tv = v;
    }

    public static void glTexCoord2f(float u, float v) {
        if (record(() -> glTexCoord2f(u, v))) return;
        tu = u;
        tv = v;
    }

    public static void glVertex3d(double x, double y, double z) {
        if (record(() -> glVertex3d(x, y, z))) return;
        if (building == null) {
            throw new IllegalStateException("glVertex outside glBegin/glEnd");
        }
        if (vertexCount == 0) {
            firstX = x;
            firstY = y;
            firstZ = z;
            firstU = tu;
            firstV = tv;
            firstR = cr;
            firstG = cg;
            firstB = cb;
            firstA = ca;
            firstNX = normalX;
            firstNY = normalY;
            firstNZ = normalZ;
        }
        emit(x, y, z, tu, tv, cr, cg, cb, ca, normalX, normalY, normalZ);
        ++vertexCount;
    }

    private static void emit(double x, double y, double z, double u, double v, float r, float g, float b, float a,
                             float nx, float ny, float nz) {
        VertexConsumer vc = building.vertex(getModelView(), (float) x, (float) y, (float) z);
        if (buildingFixed) {
            vc.texture((float) u, (float) v);
            vc.color(r, g, b, a);
            vc.normal(current.peek(), nx, ny, nz);
            return;
        }
        if (buildingTextured) {
            vc.texture((float) u, (float) v);
        }
        vc.color(r, g, b, a);
    }

    public static void glVertex3f(float x, float y, float z) {
        glVertex3d(x, y, z);
    }

    public static void glVertex2d(double x, double y) {
        glVertex3d(x, y, 0);
    }

    public static void glVertex2f(float x, float y) {
        glVertex3d(x, y, 0);
    }

    public static void glEnd() {
        if (record(() -> glEnd())) return;
        if (building == null) {
            throw new IllegalStateException("glEnd without glBegin");
        }
        if (buildingMode == GL_LINE_LOOP && vertexCount > 0) {
            emit(firstX, firstY, firstZ, firstU, firstV, firstR, firstG, firstB, firstA, firstNX, firstNY, firstNZ);
        }
        BufferBuilder bb = building;
        building = null;
        BuiltBuffer built = bb.endNullable();
        if (built != null) {
            if (buildingFixed) {
                drawFixed(built);
            } else {
                draw(built, buildingTextured);
            }
        }
    }

    /** Draws a built buffer (POSITION_TEXTURE_COLOR_NORMAL) with the emulated fixed function state. */
    private static void drawFixed(BuiltBuffer built) {
        int flags = 0;
        if (texture2D) flags |= LegacyFixedShader.FLAG_TEXTURE;
        if (lighting && light0 != null && normalSet) flags |= LegacyFixedShader.FLAG_LIGHTING;
        if (lightmap) flags |= LegacyFixedShader.FLAG_LIGHTMAP;
        if (fog) flags |= LegacyFixedShader.FLAG_FOG;
        LegacyFixedShader.setUniforms(flags, light0, light1, lightmapU, lightmapV, effectiveAlphaFunc(), alphaRef);

        RenderSystem.setShaderColor(1, 1, 1, 1);
        net.minecraft.client.gl.ShaderProgram program = LegacyFixedShader.program;
        RenderSystem.setShader(() -> program);
        LightmapTextureManager lightmapManager = lightmap ?
            net.minecraft.client.MinecraftClient.getInstance().gameRenderer.getLightmapTextureManager() : null;
        if (lightmapManager != null) {
            lightmapManager.enable(); // shader texture 2
        }
        BufferRenderer.drawWithGlobalProgram(built);
        if (lightmapManager != null) {
            lightmapManager.disable();
        }
    }

    /**
     * Draws a built buffer with the emulated state (texture or not).
     */
    public static void draw(BuiltBuffer built, boolean textured) {
        if (currentProgram != 0) {
            drawWithLegacyProgram(built);
            return;
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        if (textured) {
            RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        }
        BufferRenderer.drawWithGlobalProgram(built);
    }

    private static final java.nio.FloatBuffer matBuffer = org.lwjgl.BufferUtils.createFloatBuffer(16);

    private static void drawWithLegacyProgram(BuiltBuffer built) {
        int program = currentProgram;
        org.lwjgl.opengl.GL20.glUseProgram(program);
        // Matrices of the 1.21 pipeline (vertex positions are already in model space of the emulated stack)
        // The alpha test (LegacyShaderProgram#upgradeSource)
        int locAlphaFunc = org.lwjgl.opengl.GL20.glGetUniformLocation(program, "ac_AlphaFunc");
        if (locAlphaFunc >= 0) {
            org.lwjgl.opengl.GL20.glUniform1i(locAlphaFunc, effectiveAlphaFunc());
            org.lwjgl.opengl.GL20.glUniform1f(org.lwjgl.opengl.GL20.glGetUniformLocation(program, "ac_AlphaRef"), alphaRef);
        }
        int locMV = org.lwjgl.opengl.GL20.glGetUniformLocation(program, "ModelViewMat");
        int locProj = org.lwjgl.opengl.GL20.glGetUniformLocation(program, "ProjMat");
        if (locMV >= 0) {
            matBuffer.clear();
            RenderSystem.getModelViewMatrix().get(matBuffer);
            org.lwjgl.opengl.GL20.glUniformMatrix4fv(locMV, false, matBuffer);
        }
        if (locProj >= 0) {
            matBuffer.clear();
            RenderSystem.getProjectionMatrix().get(matBuffer);
            org.lwjgl.opengl.GL20.glUniformMatrix4fv(locProj, false, matBuffer);
        }
        // Re-establish this program's texture units (vanilla draws in between may have changed them)
        for (int i = 0; i < MAX_UNITS; ++i) {
            if (boundGlIds[i] != 0) {
                RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
                RenderSystem.bindTexture(boundGlIds[i]);
            }
        }
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        BufferRenderer.draw(built);
        // Keep the program bound (legacy semantics) - it is unbound by glUseProgram(0)
        org.lwjgl.opengl.GL20.glUseProgram(program);
    }

    /**
     * Transforms a point by the current modelview matrix (helper for code that used glGetFloat(GL_MODELVIEW_MATRIX)).
     */
    public static Vector3f transform(float x, float y, float z) {
        return getModelView().transformPosition(x, y, z, new Vector3f());
    }
}
