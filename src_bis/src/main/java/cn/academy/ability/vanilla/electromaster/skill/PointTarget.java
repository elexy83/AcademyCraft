package cn.academy.ability.vanilla.electromaster.skill;

class PointTarget extends Target {

    PointTarget(double _x, double _y, double _z) {
        x = _x;
        y = _y;
        z = _z;
    }

    @Override
    public void tick() {}

    @Override
    public boolean alive() { return true; }

}
