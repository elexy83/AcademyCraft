package cn.academy.ability.vanilla.electromaster.skill;

/** Target of Mag Movement. */
public abstract class Target {
    public double x = 0d, y = 0d, z = 0d;

    public abstract void tick();

    public abstract boolean alive();
}
