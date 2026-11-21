package cn.academy.misc.media;

import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.s11n.SerializeIncluded;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * MediaAcquireData.scala.
 */
@RegDataPart(value = PlayerEntity.class)
public class MediaAcquireData extends DataPart<PlayerEntity> {

    public static MediaAcquireData get(PlayerEntity player) {
        return EntityData.get(player).getPart(MediaAcquireData.class);
    }

    @SerializeIncluded
    private BitSet bitset = new BitSet(); // Var for synchronization

    public MediaAcquireData() {
        setClientNeedSync();
        setNBTStorage();
    }

    /**
     * Install the given media. It must be internal. Should only be called in SERVER.
     */
    public void install(Media media) {
        if (media.external) {
            throw new IllegalArgumentException("requirement failed");
        }
        checkSide(Side.SERVER);

        bitset.set(MediaManager.internalMedias().indexOf(media));

        sync();
    }

    /**
     * @return All installed **internal** medias.
     */
    public List<Media> installed() {
        List<Media> internal = MediaManager.internalMedias();
        List<Media> ret = new ArrayList<>();
        for (int id = 0; id < internal.size(); ++id) {
            if (bitset.get(id)) {
                ret.add(internal.get(id));
            }
        }
        return ret;
    }

    /**
     * @return Whether a media is installed for player. True for all external media.
     */
    public boolean isInstalled(Media media) {
        return media.external || bitset.get(MediaManager.internalMedias().indexOf(media));
    }

    @Override
    public void toNBT(NbtCompound tag) {
        NbtList list = new NbtList();
        installed().forEach(media -> list.add(NbtString.of(media.id)));

        tag.put("acquired", list);
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        if (tag.contains("acquired")) {
            NbtElement acquired = tag.get("acquired");
            if (acquired instanceof NbtList list) {
                for (int i = 0; i < list.size(); ++i) {
                    List<Media> mediaList = MediaManager.internalMedias();
                    int idx = mediaList.indexOf(MediaManager.get(list.getString(i)));
                    bitset.set(idx);
                }
            }
        }
    }

}
