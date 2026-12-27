package cn.academy.ability.vanilla.liquidshadow.client;

/**
 * Liquid Hammer's movement (client only): the approved animatic v6 (tools/liquidshadow/animatic.py, POWER_DESIGN.md
 * § 7.5) in the game's time. The key goes down: the liquid runs out of both hands into the haft while they wind it back
 * (from 0.08 s), it sets fully behind at 0.8 s (the tung of the charge sound, the skill's least charge), creeps a little
 * further back and stops (1.02 s), trembling more and more as long as it is held. Released: the slam (0.24 s,
 * accelerating) drives its head into the ground in front, where the skill strikes (5 ticks after the release). The blow
 * throws the body up round the hands (seen from outside: the torso leans 85 degrees round them, the hips fold the
 * other way, the legs apart, the head stays upright), it falls back on its feet; 0.7 s after the impact the hammer
 * melts back into the hands. Angles in degrees: the arms' pitch 0 hanging, 90 forward, 180 up; the haft's angle from
 * upright toward the front.
 */
public final class HammerAnim {

    private HammerAnim() {}

    public static final double SET = 0.8, HOLD = 1.02, SLAM = 0.24, FULL = 3.0;
    static final double PITCH0 = 40, PITCH_BACK = 165, PITCH_HIT = 62, THETA0 = 12, THETA_BACK = -100;
    /** The height of the shoulders, the reach of the arms to the grip, the hammer's size (times the sheet's 2A). */
    static final double SHOULDER = 1.375, REACH = 0.5, S = 1.8;
    /** The player's model is drawn that much smaller than its own size (PlayerEntityRenderer#scale). */
    static final double K = 0.9375;
    /** After the impact: thrown up, still drifting at the top, back on its feet. */
    static final double UP = 0.26, TOP = 0.40, DOWN = 0.82;
    static final double TORSO_MAX = 85, LEGS_MAX = -55, SPREAD = 20;
    /** When the hammer melts after the impact, and for how long. */
    public static final double MELT_AT = 0.7, MELT_TIME = 0.45;
    /** A blow's end, counted from its swing. */
    public static final double END = SLAM + MELT_AT + MELT_TIME;
    /**
     * The head's centre above the ground at the impact (the animatic: its radius, the head sinks in a little); then it
     * is LiquidHammer.REACH in front, where the skill strikes.
     */
    static final double HEAD_ABOVE = 0.122 * S;

    /** What a player's hammer looks like at a moment. */
    public static final class State {
        public boolean visible;
        /** The arms' pitch, the haft's angle. */
        public double pitch, theta;
        /** 0..1: the liquid gathering (or melting), 1: the modelled hammer. */
        public double form;
        /** The hammer's size as it sets (overshoot), its head's shiver, the tremble of the charge (0..1). */
        public double scale, shiver, tremble;
        /** Seconds since its head hit the ground, -1 before. */
        public double sinceImpact;
        /** The body thrown up: the torso round the hands, the legs at the hips, the legs apart (degrees). */
        public double lean, bend, spread;
        /** 0: the charge (in first person the hammer stays beside the head), 1: the slam, in the middle. */
        public double center;

        void reset() {
            visible = false;
            pitch = PITCH0;
            theta = THETA0;
            form = 1;
            scale = 1;
            shiver = tremble = 0;
            sinceImpact = -1;
            lean = bend = spread = 0;
            center = 0;
        }
    }

    /** The arms' pitch and the haft's angle while charging, t seconds after the key went down (into out[0], out[1]). */
    static void charging(double t, double[] out) {
        if (t < SET) {
            double u = (t - 0.08) / (SET - 0.08);
            u = u <= 0 ? 0 : (1 - Math.cos(Math.PI * Math.min(1, u))) / 2;
            out[0] = PITCH0 + (PITCH_BACK - PITCH0) * u;
            out[1] = THETA0 + (THETA_BACK - THETA0) * u;
        } else if (t < HOLD) {
            double u = Math.sin(0.5 * Math.PI * (t - SET) / (HOLD - SET));
            out[0] = PITCH_BACK + 4 * u;
            out[1] = THETA_BACK - 8 * u;
        } else {
            out[0] = PITCH_BACK + 4;
            out[1] = THETA_BACK - 8;
        }
    }

    /** The charge's look t seconds after the key went down. */
    static void charge(double t, State s) {
        double[] pt = new double[2];
        charging(t, pt);
        s.visible = true;
        s.pitch = pt[0];
        s.theta = pt[1];
        s.form = Math.min(1, t / SET);
        if (t >= SET) {
            double dt = t - SET;
            s.scale = 1 + 0.05 * Math.exp(-dt / 0.06) * Math.cos(dt * 60);
            s.shiver = dt < 1 ? 0.012 * Math.exp(-dt / 0.45) * Math.sin(2 * Math.PI * 2.5 * dt) : 0;
        }
        s.tremble = Math.max(0, Math.min(1, (t - HOLD) / (FULL - HOLD)));
    }

    /** A blow ts seconds after its swing, from the arms' pitch p0 and the haft's angle th0 to the impact at thetaHit. */
    static void blow(double ts, double p0, double th0, double thetaHit, State s) {
        s.visible = true;
        if (ts < SLAM) {
            double u = Math.pow(ts / SLAM, 2.2);
            s.pitch = p0 + (PITCH_HIT - p0) * u;
            s.theta = th0 + (thetaHit - th0) * u;
            s.center = LiquidForms.ease(ts / SLAM);
            return;
        }
        double t = ts - SLAM;
        s.pitch = PITCH_HIT;
        s.theta = thetaHit;
        s.center = 1;
        s.sinceImpact = t;
        double jolt = t >= DOWN ? 3.0 * Math.exp(-(t - DOWN) / 0.09) * Math.sin((t - DOWN) * 30) : 0;
        s.lean = TORSO_MAX * lift(t) + jolt;
        s.bend = LEGS_MAX * lift(t - 0.06);
        s.spread = SPREAD * lift(t - 0.08);
        s.shiver = 0.025 * Math.exp(-t / 0.25) * Math.sin(2 * Math.PI * 2.5 * t);
        s.form = 1 - LiquidForms.ease((t - MELT_AT) / MELT_TIME);
    }

    /** 0..1: thrown up fast after the impact (t seconds after it), held, falling back smoothly. */
    static double lift(double t) {
        if (t < 0) {
            return 0;
        }
        if (t < UP) {
            return Math.sin(0.5 * Math.PI * t / UP) * 0.97;
        }
        if (t < TOP) {
            return 0.97 + 0.03 * Math.sin(0.5 * Math.PI * (t - UP) / (TOP - UP));
        }
        if (t < DOWN) {
            double u = (t - TOP) / (DOWN - TOP);
            return 1 - u * u * (3 - 2 * u);
        }
        return 0;
    }

    /** The grip (between both hands) for the arms' pitch, from the feet: {forward, up} (the player drawn smaller). */
    static double[] grip(double pitch) {
        double a = Math.toRadians(pitch);
        return new double[] { K * REACH * Math.sin(a), K * (SHOULDER - REACH * Math.cos(a)) };
    }

    /** The haft's direction for its angle: {left, forward, up} (a hair to the left, as in the animatic). */
    static double[] haft(double theta) {
        double a = Math.toRadians(theta);
        double l = 0.03, f = Math.sin(a), u = Math.cos(a), n = Math.sqrt(l * l + f * f + u * u);
        return new double[] { l / n, f / n, u / n };
    }

    // ---- a player's hammer, kept by his EntityLSAttach (client only)

    /** Follows the charge (LiquidShadowData#hammer): when it starts, and when it stops without a blow. */
    public static void update(cn.academy.ability.vanilla.liquidshadow.entity.EntityLSAttach e, boolean charging,
                              double time) {
        if (charging) {
            if (e.hammerSince == 0 && !(e.swingAt > 0 && time - e.swingAt < END)) {
                e.hammerSince = time;
            }
        } else if (e.hammerSince != 0) {
            if (e.swingAt < e.hammerSince) { // let go before it set, or cancelled: it melts away
                double t = time - e.hammerSince;
                double[] pt = new double[2];
                charging(t, pt);
                e.endPitch = pt[0];
                e.endTheta = pt[1];
                e.endForm = Math.min(1, t / SET);
                e.endAt = time;
            }
            e.hammerSince = 0;
        }
    }

    /** The blow begins (LSEffects#swing): from where the hammer is now; dy: the ground where it strikes, from the feet. */
    public static void swing(cn.academy.ability.vanilla.liquidshadow.entity.EntityLSAttach e, double time, double dy) {
        if (e.hammerSince > 0) {
            double[] pt = new double[2];
            charging(time - e.hammerSince, pt);
            e.swingPitch = pt[0];
            e.swingTheta = pt[1];
        } else if (e.endAt > 0 && time - e.endAt < 0.5) {
            e.swingPitch = e.endPitch;
            e.swingTheta = e.endTheta;
        } else {
            e.swingPitch = PITCH_BACK + 4;
            e.swingTheta = THETA_BACK - 8;
        }
        e.endAt = 0;
        e.swingAt = time;
        e.thetaHit = impactTheta(dy);
        e.meltSounded = false;
    }

    /** What the hammer of that attach looks like now. */
    public static void state(cn.academy.ability.vanilla.liquidshadow.entity.EntityLSAttach e, double time, State s) {
        s.reset();
        if (e.swingAt > 0 && time - e.swingAt < END) {
            blow(time - e.swingAt, e.swingPitch, e.swingTheta, e.thetaHit, s);
        } else if (e.hammerSince > 0) {
            charge(time - e.hammerSince, s);
        } else if (e.endAt > 0 && time - e.endAt < 0.42) {
            s.visible = true;
            s.pitch = e.endPitch;
            s.theta = e.endTheta;
            double k = time - e.endAt - 0.12; // (a moment, in case the blow is on its way)
            s.form = k <= 0 ? e.endForm : e.endForm * (1 - LiquidForms.ease(k / 0.3));
        }
    }

    /** The haft's angle at the impact when the ground there is dy above the feet. */
    public static double impactTheta(double dy) {
        double[] g = grip(PITCH_HIT);
        double c = (dy + HEAD_ABOVE - g[1]) * Math.sqrt(1 + 0.03 * 0.03) / S;
        return Math.max(92, Math.min(165, Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, c))))));
    }

}
