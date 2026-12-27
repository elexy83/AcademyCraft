package cn.academy.ability.vanilla.liquidshadow.client;

/**
 * A shape of liquid metal (client only): rows x cols points, each row a ring around a spine (or a strip), the rows
 * possibly looping too (a torus). Its normals are computed from the grid itself, so that any deformation (ripples,
 * melting) is shaded right. Built by the static builders, then drawn at once by LiquidMetal (one shared grid: build,
 * draw, build the next). A tint, optionally a shade per point (the dark hollows of the puppet's face), outlined in
 * black or not. The math of tools/liquidshadow/liquid.py.
 */
public final class MetalGrid {

    /** The metal (the satin of ls_matcap.png, tinted), or flat black (its black corner). */
    public static final int CHROME = 0, BLACK = 2;

    public int rows, cols;
    public boolean closedCols, closedRows;
    public double[] x = new double[0], y = new double[0], z = new double[0];
    public double[] nx = new double[0], ny = new double[0], nz = new double[0];
    /** The tint (multiplies the metal). */
    public float r, g, b;
    public int flat;
    /** A shade per point (multiplies the tint), when useShade. */
    public float[] sh = new float[0];
    public boolean useShade;
    /** Drawn with a black outline (when the drawing has one). */
    public boolean outline;

    private static final MetalGrid SHARED = new MetalGrid();

    private MetalGrid() {}

    /** The shared grid, emptied, sized rows x cols (rings closed, rows open, chrome, white tint). */
    public static MetalGrid get(int rows, int cols) {
        MetalGrid m = SHARED;
        int n = rows * cols;
        if (m.x.length < n) {
            int cap = Math.max(n, m.x.length * 2);
            m.x = new double[cap];
            m.y = new double[cap];
            m.z = new double[cap];
            m.nx = new double[cap];
            m.ny = new double[cap];
            m.nz = new double[cap];
            m.sh = new float[cap];
        }
        m.rows = rows;
        m.cols = cols;
        m.closedCols = true;
        m.closedRows = false;
        m.r = m.g = m.b = 1;
        m.flat = CHROME;
        m.useShade = false;
        m.outline = true;
        return m;
    }

    public int size() {
        return rows * cols;
    }

    public void set(int k, double px, double py, double pz) {
        x[k] = px;
        y[k] = py;
        z[k] = pz;
    }

    public MetalGrid tint(float r, float g, float b) {
        this.r = r;
        this.g = g;
        this.b = b;
        return this;
    }

    public MetalGrid flat(int flat) {
        this.flat = flat;
        if (flat == BLACK) {
            outline = false;
        }
        return this;
    }

    public MetalGrid outline(boolean outline) {
        this.outline = outline;
        return this;
    }

    // ---- transforms

    /** p = origin + m * (p * scale), m a 3x3 rotation given by its rows. */
    public void transform(double[] m, double scale, double ox, double oy, double oz) {
        int n = size();
        for (int k = 0; k < n; ++k) {
            double px = x[k] * scale, py = y[k] * scale, pz = z[k] * scale;
            x[k] = ox + m[0] * px + m[1] * py + m[2] * pz;
            y[k] = oy + m[3] * px + m[4] * py + m[5] * pz;
            z[k] = oz + m[6] * px + m[7] * py + m[8] * pz;
        }
    }

    public void translate(double ox, double oy, double oz) {
        int n = size();
        for (int k = 0; k < n; ++k) {
            x[k] += ox;
            y[k] += oy;
            z[k] += oz;
        }
    }

    // ---- normals

    /**
     * The normals, from the grid: the cross product of its directions along the rows and the columns (central
     * differences); a row collapsed to a point (a pole) points away from the next row; outward for rings.
     */
    public void computeNormals() {
        int R = rows, C = cols;
        double sum = 0;
        for (int i = 0; i < R; ++i) {
            int ip = closedRows ? (i + 1) % R : Math.min(R - 1, i + 1);
            int im = closedRows ? (i - 1 + R) % R : Math.max(0, i - 1);
            boolean pole = true;
            for (int j = 0; j < C; ++j) {
                int jp = closedCols ? (j + 1) % C : Math.min(C - 1, j + 1);
                int jm = closedCols ? (j - 1 + C) % C : Math.max(0, j - 1);
                int k = i * C + j;
                double ax = x[i * C + jp] - x[i * C + jm], ay = y[i * C + jp] - y[i * C + jm], az = z[i * C + jp] - z[i * C + jm];
                double bx = x[ip * C + j] - x[im * C + j], by = y[ip * C + j] - y[im * C + j], bz = z[ip * C + j] - z[im * C + j];
                double cx = ay * bz - az * by, cy = az * bx - ax * bz, cz = ax * by - ay * bx;
                double ln = Math.sqrt(cx * cx + cy * cy + cz * cz);
                if (ax * ax + ay * ay + az * az > 1e-18 && ln > 1e-10) {
                    pole = false;
                    nx[k] = cx / ln;
                    ny[k] = cy / ln;
                    nz[k] = cz / ln;
                } else {
                    nx[k] = ny[k] = nz[k] = 0;
                }
            }
            if (pole) {
                // away from the next row's middle
                int o = i + 1 < R ? i + 1 : i - 1;
                double ox = 0, oy = 0, oz = 0, px = 0, py = 0, pz = 0;
                for (int j = 0; j < C; ++j) {
                    ox += x[o * C + j];
                    oy += y[o * C + j];
                    oz += z[o * C + j];
                    px += x[i * C + j];
                    py += y[i * C + j];
                    pz += z[i * C + j];
                }
                double dx = (px - ox) / C, dy = (py - oy) / C, dz = (pz - oz) / C, ln = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (ln < 1e-12) {
                    dx = 0;
                    dy = 1;
                    dz = 0;
                    ln = 1;
                }
                for (int j = 0; j < C; ++j) {
                    int k = i * C + j;
                    nx[k] = dx / ln;
                    ny[k] = dy / ln;
                    nz[k] = dz / ln;
                }
            } else {
                // points without a normal (a degenerate spot of a row): their neighbor's
                for (int j = 0; j < C; ++j) {
                    int k = i * C + j;
                    if (nx[k] == 0 && ny[k] == 0 && nz[k] == 0) {
                        int k2 = i * C + (j + 1) % C;
                        nx[k] = nx[k2];
                        ny[k] = ny[k2];
                        nz[k] = nz[k2];
                    }
                }
            }
            if (closedCols) {
                double mx = 0, my = 0, mz = 0;
                for (int j = 0; j < C; ++j) {
                    mx += x[i * C + j];
                    my += y[i * C + j];
                    mz += z[i * C + j];
                }
                mx /= C;
                my /= C;
                mz /= C;
                for (int j = 0; j < C; ++j) {
                    int k = i * C + j;
                    sum += (x[k] - mx) * nx[k] + (y[k] - my) * ny[k] + (z[k] - mz) * nz[k];
                }
            }
        }
        if (closedCols && sum < 0) {
            int n = size();
            for (int k = 0; k < n; ++k) {
                nx[k] = -nx[k];
                ny[k] = -ny[k];
                nz[k] = -nz[k];
            }
        }
    }

    // ---- builders

    /**
     * Rings around a spine (n points): ring i of half widths rx[i] (along the frame's a) and ry[i] (along b), the
     * frames parallel transported from a0 (projected; null: chosen), turned by twist[i] (null: none).
     */
    public static MetalGrid loft(double[] px, double[] py, double[] pz, double[] rx, double[] ry, int n, int sides,
                                 double[] a0, double[] twist) {
        MetalGrid m = get(n, sides);
        double tx = 0, ty = 1, tz = 0, ax = 0, ay = 0, az = 0;
        for (int i = 0; i < n; ++i) {
            int i1 = Math.min(n - 1, i + 1), i0 = Math.max(0, i - 1);
            double dx = px[i1] - px[i0], dy = py[i1] - py[i0], dz = pz[i1] - pz[i0];
            double ln = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (ln > 1e-12) {
                tx = dx / ln;
                ty = dy / ln;
                tz = dz / ln;
            }
            if (i == 0) {
                boolean ok = false;
                if (a0 != null) {
                    double d = a0[0] * tx + a0[1] * ty + a0[2] * tz;
                    ax = a0[0] - tx * d;
                    ay = a0[1] - ty * d;
                    az = a0[2] - tz * d;
                    double la = Math.sqrt(ax * ax + ay * ay + az * az);
                    if (la > 1e-6) {
                        ax /= la;
                        ay /= la;
                        az /= la;
                        ok = true;
                    }
                }
                if (!ok) {
                    // cross(up, t)
                    double ux = 0, uy = 1, uz = 0;
                    if (Math.abs(ty) > 0.9) {
                        ux = 1;
                        uy = 0;
                    }
                    ax = uy * tz - uz * ty;
                    ay = uz * tx - ux * tz;
                    az = ux * ty - uy * tx;
                    double la = Math.sqrt(ax * ax + ay * ay + az * az);
                    if (la < 1e-9) {
                        ax = 1;
                        ay = az = 0;
                        la = 1;
                    }
                    ax /= la;
                    ay /= la;
                    az /= la;
                }
            } else {
                double d = ax * tx + ay * ty + az * tz;
                double bx = ax - tx * d, by = ay - ty * d, bz = az - tz * d;
                double la = Math.sqrt(bx * bx + by * by + bz * bz);
                if (la > 1e-9) {
                    ax = bx / la;
                    ay = by / la;
                    az = bz / la;
                }
            }
            // b = t x a
            double bx = ty * az - tz * ay, by = tz * ax - tx * az, bz = tx * ay - ty * ax;
            double fax = ax, fay = ay, faz = az, fbx = bx, fby = by, fbz = bz;
            if (twist != null && twist[i] != 0) {
                double c = Math.cos(twist[i]), s = Math.sin(twist[i]);
                fax = ax * c + bx * s;
                fay = ay * c + by * s;
                faz = az * c + bz * s;
                fbx = bx * c - ax * s;
                fby = by * c - ay * s;
                fbz = bz * c - az * s;
            }
            for (int j = 0; j < sides; ++j) {
                double ang = Math.PI * 2 * j / sides, ca = Math.cos(ang) * rx[i], sa = Math.sin(ang) * ry[i];
                m.set(i * sides + j, px[i] + fax * ca + fbx * sa, py[i] + fay * ca + fby * sa, pz[i] + faz * ca + fbz * sa);
            }
        }
        return m;
    }

    /**
     * Parallel transported frames along a polyline (n points): unit tangents t, axes a (from a0 projected, else
     * chosen) and b = t x a, into the arrays (3 per point). The same frames as {@link #loft}.
     */
    public static void frames(double[] px, double[] py, double[] pz, int n, double[] a0, double[] T, double[] A,
                              double[] B) {
        double tx = 0, ty = 1, tz = 0, ax = 0, ay = 0, az = 0;
        for (int i = 0; i < n; ++i) {
            int i1 = Math.min(n - 1, i + 1), i0 = Math.max(0, i - 1);
            double dx = px[i1] - px[i0], dy = py[i1] - py[i0], dz = pz[i1] - pz[i0];
            double ln = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (ln > 1e-12) {
                tx = dx / ln;
                ty = dy / ln;
                tz = dz / ln;
            }
            if (i == 0) {
                boolean ok = false;
                if (a0 != null) {
                    double d = a0[0] * tx + a0[1] * ty + a0[2] * tz;
                    ax = a0[0] - tx * d;
                    ay = a0[1] - ty * d;
                    az = a0[2] - tz * d;
                    double la = Math.sqrt(ax * ax + ay * ay + az * az);
                    if (la > 1e-6) {
                        ax /= la;
                        ay /= la;
                        az /= la;
                        ok = true;
                    }
                }
                if (!ok) {
                    double ux = 0, uy = 1, uz = 0;
                    if (Math.abs(ty) > 0.9) {
                        ux = 1;
                        uy = 0;
                    }
                    ax = uy * tz - uz * ty;
                    ay = uz * tx - ux * tz;
                    az = ux * ty - uy * tx;
                    double la = Math.sqrt(ax * ax + ay * ay + az * az);
                    if (la < 1e-9) {
                        ax = 1;
                        ay = az = 0;
                        la = 1;
                    }
                    ax /= la;
                    ay /= la;
                    az /= la;
                }
            } else {
                double d = ax * tx + ay * ty + az * tz;
                double bx = ax - tx * d, by = ay - ty * d, bz = az - tz * d;
                double la = Math.sqrt(bx * bx + by * by + bz * bz);
                if (la > 1e-9) {
                    ax = bx / la;
                    ay = by / la;
                    az = bz / la;
                }
            }
            T[i * 3] = tx;
            T[i * 3 + 1] = ty;
            T[i * 3 + 2] = tz;
            A[i * 3] = ax;
            A[i * 3 + 1] = ay;
            A[i * 3 + 2] = az;
            B[i * 3] = ty * az - tz * ay;
            B[i * 3 + 1] = tz * ax - tx * az;
            B[i * 3 + 2] = tx * ay - ty * ax;
        }
    }

    private static double[] FT = new double[0], FA = new double[0], FB = new double[0];

    private static void ensureFrames(int n) {
        if (FT.length < n * 3) {
            FT = new double[n * 3];
            FA = new double[n * 3];
            FB = new double[n * 3];
        }
    }

    /**
     * Rings of superellipse sections around a spine: half width w[i] along a, depth df[i] toward front and db[i] away
     * from it, exponent e[i] (2: an ellipse, more: squarer).
     */
    public static MetalGrid loftSe(double[] px, double[] py, double[] pz, double[] w, double[] df, double[] db,
                                   double[] e, int n, int sides, double[] a0, double[] front) {
        ensureFrames(n);
        frames(px, py, pz, n, a0, FT, FA, FB);
        MetalGrid m = get(n, sides);
        for (int i = 0; i < n; ++i) {
            double ax = FA[i * 3], ay = FA[i * 3 + 1], az = FA[i * 3 + 2];
            double bx = FB[i * 3], by = FB[i * 3 + 1], bz = FB[i * 3 + 2];
            if (front != null && bx * front[0] + by * front[1] + bz * front[2] < 0) {
                bx = -bx;
                by = -by;
                bz = -bz;
            }
            double q = 2.0 / e[i];
            for (int j = 0; j < sides; ++j) {
                double ang = Math.PI * 2 * j / sides, ca = Math.cos(ang), sa = Math.sin(ang);
                double x = w[i] * Math.copySign(Math.pow(Math.abs(ca), q), ca);
                double z = (sa > 0 ? df[i] : db[i]) * Math.copySign(Math.pow(Math.abs(sa), q), sa);
                m.set(i * sides + j, px[i] + ax * x + bx * z, py[i] + ay * x + by * z, pz[i] + az * x + bz * z);
            }
        }
        return m;
    }

    private static final double[] DX = new double[53], DY = new double[53], DZ = new double[53], DL = new double[53];

    /**
     * n points along a -> m -> b, the corner at m rounded (radius roundR, a quadratic curve), evenly spaced, into
     * px/py/pz, with the fraction of the length at each point into fr.
     */
    public static void bendSpine(double[] a, double[] m, double[] b, int n, double roundR, double[] px, double[] py,
                                 double[] pz, double[] fr) {
        double d1 = Math.sqrt(sq(m[0] - a[0]) + sq(m[1] - a[1]) + sq(m[2] - a[2]));
        double d2 = Math.sqrt(sq(b[0] - m[0]) + sq(b[1] - m[1]) + sq(b[2] - m[2]));
        double r = Math.min(roundR, Math.min(0.45 * d1, 0.45 * d2));
        double[] p1 = new double[3], p2 = new double[3];
        for (int k = 0; k < 3; ++k) {
            p1[k] = m[k] + (d1 > 1e-12 ? (a[k] - m[k]) / d1 : 0) * r;
            p2[k] = m[k] + (d2 > 1e-12 ? (b[k] - m[k]) / d2 : 0) * r;
        }
        int c = 0;
        for (int k = 0; k < 20; ++k, ++c) {
            double s = k / 20.0;
            DX[c] = a[0] + (p1[0] - a[0]) * s;
            DY[c] = a[1] + (p1[1] - a[1]) * s;
            DZ[c] = a[2] + (p1[2] - a[2]) * s;
        }
        for (int k = 0; k < 12; ++k, ++c) {
            double s = k / 12.0, w0 = (1 - s) * (1 - s), w1 = 2 * s * (1 - s), w2 = s * s;
            DX[c] = p1[0] * w0 + m[0] * w1 + p2[0] * w2;
            DY[c] = p1[1] * w0 + m[1] * w1 + p2[1] * w2;
            DZ[c] = p1[2] * w0 + m[2] * w1 + p2[2] * w2;
        }
        for (int k = 0; k <= 20; ++k, ++c) {
            double s = k / 20.0;
            DX[c] = p2[0] + (b[0] - p2[0]) * s;
            DY[c] = p2[1] + (b[1] - p2[1]) * s;
            DZ[c] = p2[2] + (b[2] - p2[2]) * s;
        }
        DL[0] = 0;
        for (int k = 1; k < c; ++k) {
            DL[k] = DL[k - 1] + Math.sqrt(sq(DX[k] - DX[k - 1]) + sq(DY[k] - DY[k - 1]) + sq(DZ[k] - DZ[k - 1]));
        }
        double total = DL[c - 1];
        int j = 0;
        for (int i = 0; i < n; ++i) {
            double s = total * i / (n - 1);
            while (j < c - 2 && DL[j + 1] < s) {
                ++j;
            }
            double seg = DL[j + 1] - DL[j], t = seg < 1e-12 ? 0 : (s - DL[j]) / seg;
            px[i] = DX[j] + (DX[j + 1] - DX[j]) * t;
            py[i] = DY[j] + (DY[j + 1] - DY[j]) * t;
            pz[i] = DZ[j] + (DZ[j + 1] - DZ[j]) * t;
            fr[i] = total > 0 ? s / total : 0;
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    /** An ellipsoid: rows from the bottom pole to the top one; frame: its x, y, z axes (9 values), null: the world's. */
    public static MetalGrid ellipsoid(double cx, double cy, double cz, double rx, double ry, double rz, int lat, int lon,
                                      double[] frame) {
        MetalGrid m = get(lat + 1, lon);
        for (int i = 0; i <= lat; ++i) {
            double th = Math.PI * i / lat, yy = -Math.cos(th) * ry, s = Math.sin(th);
            for (int j = 0; j < lon; ++j) {
                double ph = Math.PI * 2 * j / lon, xx = s * Math.cos(ph) * rx, zz = s * Math.sin(ph) * rz;
                if (frame == null) {
                    m.set(i * lon + j, cx + xx, cy + yy, cz + zz);
                } else {
                    m.set(i * lon + j, cx + frame[0] * xx + frame[3] * yy + frame[6] * zz,
                            cy + frame[1] * xx + frame[4] * yy + frame[7] * zz,
                            cz + frame[2] * xx + frame[5] * yy + frame[8] * zz);
                }
            }
        }
        return m;
    }

    /** A torus around c, of radius R and section r, in the plane of the given normal (unit). */
    public static MetalGrid torus(double cx, double cy, double cz, double R, double r, double nx, double ny, double nz,
                                  int n1, int n2) {
        MetalGrid m = get(n1, n2);
        m.closedRows = true;
        // a = normal x (1, 0, 0) or (0, 0, 1)
        double ux = Math.abs(nx) < 0.9 ? 1 : 0, uz = Math.abs(nx) < 0.9 ? 0 : 1;
        double ax = ny * uz, ay = nz * ux - nx * uz, az = -ny * ux;
        double la = Math.sqrt(ax * ax + ay * ay + az * az);
        ax /= la;
        ay /= la;
        az /= la;
        double bx = ny * az - nz * ay, by = nz * ax - nx * az, bz = nx * ay - ny * ax;
        for (int i = 0; i < n1; ++i) {
            double t = Math.PI * 2 * i / n1, c = Math.cos(t), s = Math.sin(t);
            double dx = ax * c + bx * s, dy = ay * c + by * s, dz = az * c + bz * s;
            for (int j = 0; j < n2; ++j) {
                double u = Math.PI * 2 * j / n2, k = R + r * Math.cos(u), h = r * Math.sin(u);
                m.set(i * n2 + j, cx + dx * k + nx * h, cy + dy * k + ny * h, cz + dz * k + nz * h);
            }
        }
        return m;
    }

    /**
     * The spine and radii of a capsule from a to b (radius ra to rb, rows segments) with rounded caps of `caps` rows,
     * written into the arrays from index 0; returns the number of points (rows + 1 + 2 caps).
     */
    public static int capsuleSpine(double[] a, double[] b, double ra, double rb, int rows, int caps, double[] px,
                                   double[] py, double[] pz, double[] rad) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], ln = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (ln < 1e-9) {
            dx = 0;
            dy = 1;
            dz = 0;
        } else {
            dx /= ln;
            dy /= ln;
            dz /= ln;
        }
        int n = 0;
        for (int k = caps; k > 0; --k) {
            double ph = Math.PI / 2 * k / caps, s = ra * Math.sin(ph);
            px[n] = a[0] - dx * s;
            py[n] = a[1] - dy * s;
            pz[n] = a[2] - dz * s;
            rad[n++] = k < caps ? ra * Math.cos(ph) : 0;
        }
        for (int k = 0; k <= rows; ++k) {
            double s = (double) k / rows;
            px[n] = a[0] + (b[0] - a[0]) * s;
            py[n] = a[1] + (b[1] - a[1]) * s;
            pz[n] = a[2] + (b[2] - a[2]) * s;
            rad[n++] = ra + (rb - ra) * s;
        }
        for (int k = 1; k <= caps; ++k) {
            double ph = Math.PI / 2 * k / caps, s = rb * Math.sin(ph);
            px[n] = b[0] + dx * s;
            py[n] = b[1] + dy * s;
            pz[n] = b[2] + dz * s;
            rad[n++] = k < caps ? rb * Math.cos(ph) : 0;
        }
        return n;
    }

}
