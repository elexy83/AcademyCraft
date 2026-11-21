package cn.lambdalib2.datapart;

import cn.lambdalib2.s11n.nbt.NBTS11n;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;

/**
 * A data tag for storage-only, lightweight stuffs
 * @author WeAthFolD
 */
@RegDataPart(PlayerEntity.class)
public class PlayerDataTag extends DataPart<PlayerEntity> {

    public static PlayerDataTag get(PlayerEntity player) {
        return EntityData.get(player).getPart(PlayerDataTag.class);
    }

    private NbtCompound theTag = new NbtCompound();

    {
        setNBTStorage();
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        theTag = tag;
    }

    @Override
    public void toNBT(NbtCompound tag) {
        NBTS11n.write(tag, theTag);
    }

    public NbtCompound getTag() {
        if(theTag == null)
            theTag = new NbtCompound();
        return theTag;
    }

}
