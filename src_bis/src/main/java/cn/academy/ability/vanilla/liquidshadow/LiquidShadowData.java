package cn.academy.ability.vanilla.liquidshadow;

import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.s11n.SerializeIncluded;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;

/**
 * Liquid Shadow data of a player (not part of the original mod): the capsules stored in the sky by Spike Rain (saved),
 * and what his liquid is doing for the rendering of every player around (the hammer being charged, the javelin being
 * aimed).
 */
@RegDataPart(value = PlayerEntity.class)
public class LiquidShadowData extends DataPart<PlayerEntity> {

    public static LiquidShadowData get(PlayerEntity player) {
        return EntityData.get(player).getPart(LiquidShadowData.class);
    }

    /** At most 10 capsules in the sky. */
    public static final int MAX_SKY = 10;

    @SerializeIncluded
    public int sky;
    @SerializeIncluded
    public boolean hammer, javelin;

    private boolean dirty;
    private int ticker;

    public LiquidShadowData() {
        setTick(true);
        setNBTStorage();
        setClientNeedSync();
        setServerSyncRange(64);
    }

    public void setSky(int value) {
        sky = Math.max(0, Math.min(MAX_SKY, value));
        dirty = true;
    }

    public void setHammer(boolean value) {
        hammer = value;
        dirty = true;
    }

    public void setJavelin(boolean value) {
        javelin = value;
        dirty = true;
    }

    @Override
    public void tick() {
        if (isClient()) {
            return;
        }
        ++ticker;
        if (dirty || ticker % 100 == 0) {
            dirty = false;
            sync();
        }
    }

    @Override
    public void toNBT(NbtCompound tag) {
        tag.putInt("Sky", sky);
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        sky = tag.getInt("Sky");
        hammer = javelin = false;
    }

}
