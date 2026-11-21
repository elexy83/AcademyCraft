package cn.academy.ability.vanilla.electromaster.skill;

import cn.lambdalib2.s11n.SerializeIncluded;
import cn.lambdalib2.s11n.SerializeNullable;
import cn.lambdalib2.s11n.network.NetworkS11nType;
import net.minecraft.util.math.Vec3d;

@NetworkS11nType
class MovingObjectData {
    @SerializeIncluded
    boolean isNull = false;
    @SerializeIncluded
    int blockX = 0;
    @SerializeIncluded
    int blockY = 0;
    @SerializeIncluded
    int blockZ = 0;
    @SerializeIncluded
    boolean isEntity = false;
    @SerializeIncluded
    double entityEyeHeight = 0d;
    @SerializeIncluded
    @SerializeNullable
    Vec3d hitVec = null;
}
