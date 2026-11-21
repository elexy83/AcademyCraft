package cn.academy.client;

import net.minecraft.util.math.Vec3d;

/**
 * Port of CameraPosition (client only).
 * <p>
 * Only getVec3d is used by the mod, and it always returned the zero vector (the GL origin): get(), the camera position
 * read back from the modelview matrix every frame, has no user and isn't ported.
 */
public final class CameraPosition {

    private CameraPosition() {}

    private static final Vec3d zero = new Vec3d(0, 0, 0);

    public static Vec3d getVec3d() {
        return zero;
    }

}
