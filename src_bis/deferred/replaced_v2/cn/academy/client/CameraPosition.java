package cn.academy.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.util.Side;
import org.lwjgl.BufferUtils;
import org.lwjgl.util.vector.Matrix4f;
import org.joml.Vector3f;

import java.nio.FloatBuffer;

import static cn.lambdalib2.render.legacy.GL11.*;

/**
 * This class stores render camera position in world space each frame.
 */
public class CameraPosition {

    /* @StateEventCallback */
    private static void _init() {
        MinecraftForge.EVENT_BUS.register(new CameraPosition());
    }

    private CameraPosition() {}

    private static Vector3f result;

    private static final Matrix4f matrix = new Matrix4f();
    private static final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(16);

    public static Vector3f get() {
        if (result == null) {
            MinecraftClient mc = MinecraftClient.getInstance();
            PlayerEntity p = mc.player;
            return new Vector3f((float) p.getX(), (float) p.getY(), (float) p.getZ());
        } else {
            return new Vector3f(result);
        }
    }

    private static final Vec3d zero = new Vec3d(0, 0, 0);

    public static Vec3d getVec3d() {
        return zero;
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent evt) {
        // update result
        floatBuffer.clear();

        glGetFloat(GL_MODELVIEW_MATRIX, floatBuffer);
        matrix.load(floatBuffer);

        matrix.invert();

        if (result == null) {
            result = new Vector3f();
        }

        result.set(matrix.m30, matrix.m31, matrix.m32);
    }

}