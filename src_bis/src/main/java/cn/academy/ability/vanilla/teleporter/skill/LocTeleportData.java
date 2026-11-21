package cn.academy.ability.vanilla.teleporter.skill;

import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.s11n.SerializeIncluded;
import cn.lambdalib2.s11n.nbt.NBTS11n;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;

import java.util.ArrayList;
import java.util.List;

/**
 * object LocTeleportData and class LocTeleportData of LocationTeleport.scala: the saved locations of a player.
 */
@RegDataPart(value = PlayerEntity.class)
public class LocTeleportData extends DataPart<PlayerEntity> {

    public static LocTeleportData get(PlayerEntity player) {
        return EntityData.get(player).getPart(LocTeleportData.class);
    }

    @SerializeIncluded
    public ArrayList<Location> locationList = new ArrayList<>();

    public LocTeleportData() {
        setNBTStorage();
        setClientNeedSync();
    }

    @Override
    public void toNBT(NbtCompound tag) {
        NBTS11n.write(tag, this);
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        NBTS11n.read(tag, this);
    }

    public void add(String name, int dim, float x, float y, float z) {
        checkSide(Side.SERVER);
        locationList.add(new Location(name, dim, x, y, z, locationList.size()));
        sync();
    }

    public void remove(int id) {
        checkSide(Side.SERVER);
        locationList.remove(id);
        for (int idx = 0; idx < locationList.size(); ++idx) {
            locationList.get(idx).id = idx;
        }
        sync();
    }

    public List<Location> locations() {
        return new ArrayList<>(locationList);
    }

}
