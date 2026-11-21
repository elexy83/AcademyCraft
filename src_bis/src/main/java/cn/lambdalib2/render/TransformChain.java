package cn.lambdalib2.render;

import org.joml.Matrix4f;

/**
 * Port of LambdaLib2's TransformChain on JOML. Each operation pre-multiplies the result
 * (LWJGL2 {@code Matrix4f.mul(_temp, _result, _result)} = {@code _result.mulLocal(_temp)}), so the operations apply
 * to a vertex in call order.
 */
public class TransformChain {

    private static final Matrix4f _temp = new Matrix4f();

    private final Matrix4f _result = new Matrix4f();

    public TransformChain() {
    }

    public TransformChain(Matrix4f other) {
        _result.set(other);
    }

    public TransformChain translate(float dx, float dy, float dz) {
        TransformUtils.translate(dx, dy, dz, _temp);
        return applyTemp();
    }

    public TransformChain rotate(float x, float y, float z) {
        TransformUtils.rotateEuler(x, y, z, _temp);
        return applyTemp();
    }

    public TransformChain scale(float sx, float sy, float sz) {
        TransformUtils.scale(sx, sy, sz, _temp);
        return applyTemp();
    }

    public TransformChain scale(float s) {
        TransformUtils.scale(s, _temp);
        return applyTemp();
    }

    private TransformChain applyTemp() {
        _result.mulLocal(_temp);
        return this;
    }

    public Matrix4f build() {
        return _result;
    }
}
