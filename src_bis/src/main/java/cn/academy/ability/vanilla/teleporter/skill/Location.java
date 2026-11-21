package cn.academy.ability.vanilla.teleporter.skill;

import cn.lambdalib2.s11n.SerializeStrategy;
import cn.lambdalib2.s11n.SerializeStrategy.ExposeStrategy;
import cn.lambdalib2.s11n.network.NetworkS11nType;

/**
 * class Location of LocationTeleport.scala: a saved location (dim: the dimension number, see
 * {@link LocationTeleport#dimensionId}).
 */
@NetworkS11nType
@SerializeStrategy(strategy = ExposeStrategy.ALL)
public class Location {

    public String name;
    public int dim;
    public float x;
    public float y;
    public float z;
    public int id;

    public Location() {}

    public Location(String _name, int _dim, float x2, float y2, float z2, int _id) {
        name = _name;
        dim = _dim;
        x = x2;
        y = y2;
        z = z2;
        id = _id;
    }

}
