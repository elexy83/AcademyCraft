package cn.academy.enemy.baba.client;

import cn.academy.enemy.client.BoneModel;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Local poses of the bones of a {@link BoneModel} (client only): a rotation and an offset per bone, applied at its
 * pivot; forward kinematics gives the model space matrices (the same as bm.fk in tools/baba, and fk in tools/robot/robots.py).
 * Used by the dog, the mantis and the robots.
 */
public final class BonePose {

    public final BoneModel model;
    public final Quaternionf[] rot;
    public final Vector3f[] off;

    public BonePose(BoneModel model) {
        this.model = model;
        rot = new Quaternionf[model.names.length];
        off = new Vector3f[model.names.length];
        for (int i = 0; i < rot.length; ++i) {
            rot[i] = new Quaternionf();
            off[i] = new Vector3f();
        }
    }

    /** The model space matrix of each bone (parents come before their children in the model). */
    public Matrix4f[] solve(Matrix4f root) {
        Matrix4f[] w = new Matrix4f[rot.length];
        for (int i = 0; i < rot.length; ++i) {
            int p = model.parents[i];
            Vector3f t = p < 0 ? new Vector3f(model.pivots[i]) : model.rel(i, p);
            t.add(off[i]);
            w[i] = new Matrix4f(p < 0 ? root : w[p]).translate(t).rotate(rot[i]);
        }
        return w;
    }

}
