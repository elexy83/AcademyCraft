package cn.lambdalib2.renderhook;

import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.util.Side;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;

import java.util.LinkedList;
import java.util.List;

/**
 * Port of LambdaLib2 DummyRenderData (client only): holds the render hooks of a player, drawn by an EntityDummy
 * following the player.
 */
@RegDataPart(value = PlayerEntity.class, side = Side.CLIENT)
public class DummyRenderData extends DataPart<PlayerEntity> {

    public DummyRenderData() {
        setTick(true);
    }

    public static DummyRenderData get(PlayerEntity p) {
        return EntityData.get(p).getPart(DummyRenderData.class);
    }

    private EntityDummy entity;

    List<PlayerRenderHook> renderers = new LinkedList<>();

    @Override
    public void tick() {
        if (entity != null) {
            entity.player = getEntity();
        }

        renderers.removeIf(val -> val.disposed);

        if (entity != null && renderers.size() == 0) {
            entity.discard();
            entity = null;
        }
    }

    @Override
    public void fromNBT(NbtCompound tag) {
    }

    public void addRenderHook(PlayerRenderHook hook) {
        PlayerEntity player = getEntity();

        hook.player = player;
        hook.disposed = false;

        if (entity == null || entity.isRemoved()) {
            entity = new EntityDummy(this);
            ((ClientWorld) player.getWorld()).addEntity(entity);
        }
        renderers.add(hook);
    }

    @Override
    public void toNBT(NbtCompound tag) {
    }

}
