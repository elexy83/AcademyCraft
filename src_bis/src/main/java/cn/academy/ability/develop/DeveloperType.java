package cn.academy.ability.develop;

/**
 * Enum representing ability developer hardware types.
 * Higher ordinal = more advanced (superset of previous).
 *
 * Parameters from original DeveloperType.java (Forge 1.12.2):
 *   PORTABLE : energy=10000, tps=25, cps=750
 *   NORMAL   : energy=50000, tps=20, cps=700
 *   ADVANCED : energy=200000,tps=15, cps=600
 */
public enum DeveloperType {
    PORTABLE (10000,  25,  750),
    NORMAL   (50000,  20,  700),
    ADVANCED (200000, 15,  600);

    private final double energy;
    private final int    tps;   // ticks per stimulation
    private final double cps;   // CP consumed per stimulation

    DeveloperType(double energy, int tps, double cps) {
        this.energy = energy;
        this.tps    = tps;
        this.cps    = cps;
    }

    public double getEnergy() { return energy; }
    public int    getTPS()    { return tps; }
    public double getCPS()    { return cps; }
}
