package cn.academy.ability.vanilla.liquidshadow.client;

/** Small vector math of the liquid shapes (client only): 3-vectors as double[3], 3x3 matrices row-major. */
final class LiquidMath {

    private LiquidMath() {}

    static double[] v(double x, double y, double z) {
        return new double[] { x, y, z };
    }

    static double[] add(double[] a, double[] b) {
        return v(a[0] + b[0], a[1] + b[1], a[2] + b[2]);
    }

    static double[] sub(double[] a, double[] b) {
        return v(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
    }

    static double[] scale(double[] a, double k) {
        return v(a[0] * k, a[1] * k, a[2] * k);
    }

    static double[] addScaled(double[] a, double[] b, double k) {
        return v(a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k);
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double[] cross(double[] a, double[] b) {
        return v(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
    }

    static double[] unit(double[] a) {
        double l = Math.sqrt(dot(a, a));
        return l > 1e-12 ? scale(a, 1 / l) : a;
    }

    /** The columns of a row-major rotation: its x, y, z axes (the frame of MetalGrid#ellipsoid). */
    static double[] axes(double[] m) {
        return new double[] { m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8] };
    }

    static double smoothstep(double e0, double e1, double x) {
        double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

}
