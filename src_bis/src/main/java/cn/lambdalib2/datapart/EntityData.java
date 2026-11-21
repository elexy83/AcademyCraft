package cn.lambdalib2.datapart;

import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.LivingDeathEvent;
import cn.lambdalib2.event.forge.LivingEvent;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.s11n.network.NetworkS11n.ContextException;
import cn.lambdalib2.s11n.network.NetworkS11n.NetS11nAdaptor;
import cn.lambdalib2.util.Debug;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.SideUtils;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Port of LambdaLib2 EntityData: holds every {@link DataPart} of one entity.
 * <p>
 * The Forge capability is replaced by a field injected into Entity ({@link IEntityDataHolder}); NBT is stored
 * under the entity's "LL_EntityData" tag, like the original capability storage.
 */
public final class EntityData<Ent extends Entity> {

    private static final String ID = "LL_EntityData";

    private static final List<RegData> regList = new ArrayList<>();
    private static final List<RegData> bothSideList = new ArrayList<>();
    private static final Map<Class<? extends Entity>, Boolean> neededEntityMap = new HashMap<>();

    private static boolean _baked;

    /**
     * Register a DataPart type.
     */
    @SuppressWarnings("unchecked")
    static <T extends Entity> void register(
            Class<? extends DataPart<T>> type,
            EnumSet<Side> sides,
            Predicate<Class<? extends T>> pred) {
        Debug.assert2(!_baked, "Can't register DataPart type after EntityData is used");

        RegData add = new RegData();
        add.type = (Class) type;
        add.sides = EnumSet.copyOf(sides);
        add.pred = (Predicate) pred;

        regList.add(add);
        if (add.sides.contains(Side.CLIENT) && add.sides.contains(Side.SERVER)) {
            bothSideList.add(add);
        }
    }

    public static synchronized boolean needEntityDataFor(Class<? extends Entity> type) {
        if (!_baked) {
            return false;
        }

        Boolean cached = neededEntityMap.get(type);
        if (cached != null) {
            return cached;
        }

        boolean need = false;
        for (RegData data : bothSideList) {
            if (data.pred.test(type)) {
                need = true;
                break;
            }
        }

        neededEntityMap.put(type, need);
        return need;
    }

    /**
     * Must be called once after every DataPart has been registered.
     */
    public static void bake() {
        bothSideList.sort(Comparator.comparing(lhs -> lhs.type.getName()));
        Preconditions.checkState(bothSideList.size() < Byte.MAX_VALUE);

        IntStream.range(0, bothSideList.size()).forEach(i -> bothSideList.get(i).networkID = (byte) i);

        Debug.log("EntityData baked, network participants: " +
                bothSideList.stream().map(x -> x.type.getCanonicalName()).collect(Collectors.toList()));

        NetworkS11n.addDirect(EntityData.class, adaptor);
        NetworkS11n.addDirect(DataPart.class, partAdaptor);

        _baked = true;
    }

    /**
     * Get entity's EntityData. By get it you can get other data by getPart().
     *
     * @param entity can't be null.
     */
    @SuppressWarnings("unchecked")
    public static <T extends Entity> EntityData<T> get(T entity) {
        Objects.requireNonNull(entity);
        Debug.assert2(_baked);

        if (!needEntityDataFor(entity.getClass()))
            return null;

        EntityData<T> ret = getOrCreate(entity);
        ret.checkInit();
        return ret;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Entity> EntityData<T> getOrCreate(T entity) {
        IEntityDataHolder holder = (IEntityDataHolder) entity;
        EntityData<T> ret = (EntityData<T>) holder.ll2$getEntityData();
        if (ret == null) {
            ret = new EntityData<>(entity);
            holder.ll2$setEntityData(ret);
        }
        return ret;
    }

    // ---------------------------------------------------------

    private final ImmutableMap<Class, DataPart> constructed;

    private Ent entity;

    private boolean _init = false;

    public EntityData(Ent entity) {
        Debug.assertNotNull(entity);
        this.entity = entity;

        // Construct all DataParts
        Map<Class, DataPart> map = new HashMap<>();
        for (RegData data : regList) {
            if (data.isApplicable(entity)) {
                try {
                    DataPart instance = data.type.getDeclaredConstructor().newInstance();
                    instance.entityData = this;
                    map.put(data.type, instance);
                } catch (ReflectiveOperationException ex) {
                    throw new RuntimeException(ex);
                }
            }
        }

        constructed = ImmutableMap.copyOf(map);
    }

    private void checkInit() {
        if (_init)
            return;
        _init = true;

        for (DataPart dp : constructed.values()) {
            dp.wake();
        }
    }

    public boolean isInitialized() {
        return entity != null;
    }

    /**
     * @return The datapart of exact type
     * @throws RuntimeException if no such DataPart was registered before
     */
    @SuppressWarnings("unchecked")
    public <T extends DataPart<?>> T getPart(Class<T> type) {
        return Debug.assertNotNull(
                (T) constructed.get(type),
                () -> "No DataPart of type " + type + " in " + this
        );
    }

    /**
     * @return The datapart of exact type, or null if not present
     */
    @SuppressWarnings("unchecked")
    public <T extends Entity> DataPart<T> getPartNonCreate(Class<? extends DataPart<T>> type) {
        return constructed.getOrDefault(type, null);
    }

    public Ent getEntity() {
        return entity;
    }

    public void writeNBT(NbtCompound tag_) {
        Debug.assert2(isInitialized());

        NbtCompound tag = new NbtCompound();
        constructed.values().forEach(part -> {
            if (part.needNBTStorage) {
                NbtCompound partTag = new NbtCompound();
                part.toNBT(partTag);
                tag.put(_partNBTID(part), partTag);
            }
        });

        tag_.put(ID, tag);
    }

    public void readNBT(NbtCompound tag_) {
        NbtCompound tag = tag_.getCompound(ID);
        for (DataPart dp : constructed.values()) {
            if (dp.needNBTStorage) {
                String id = _partNBTID(dp);
                if (tag.contains(id)) {
                    dp.fromNBT(tag.getCompound(id));
                }
            }
        }
    }

    private String _partNBTID(DataPart part) {
        return part.getClass().getCanonicalName();
    }

    private static byte getNetworkID(Class<? extends DataPart> type) {
        for (RegData data : bothSideList) {
            if (data.type == type) {
                return data.networkID;
            }
        }
        throw new IllegalStateException(type + " isn't registered as both side");
    }

    private static Class<? extends DataPart> getTypeFromID(byte id) {
        return bothSideList.get(id).type;
    }

    private void tick() {
        checkInit();
        for (DataPart part : constructed.values()) {
            part.callTick();
        }
    }

    // ---- Hooks (replacing the Forge event listeners) ----

    public enum EventListener {
        instance;

        @SubscribeEvent
        public void onLivingUpdate(LivingEvent.LivingUpdateEvent evt) {
            if (!_baked) return;
            EntityData<Entity> data = EntityData.get(evt.getEntityLiving());
            if (data != null) {
                data.tick();
            }
        }

        @SubscribeEvent
        public void onLivingDeath(LivingDeathEvent evt) {
            if (!_baked) return;
            if (evt.getEntityLiving() instanceof PlayerEntity) {
                EntityData<PlayerEntity> playerData = EntityData.get((PlayerEntity) evt.getEntityLiving());
                if (playerData != null) {
                    playerData.constructed.values().forEach(DataPart::onPlayerDead);
                }
            }
        }
    }

    /** PlayerEvent.Clone: keep the DataPart instance pointing at the new player, re-serialize the data. */
    public static void onPlayerClone(PlayerEntity original, PlayerEntity newPlayer) {
        if (!_baked) return;
        EntityData<PlayerEntity> data = EntityData.get(original);
        if (data != null) {
            data.entity = newPlayer;

            NbtCompound nbt = new NbtCompound();
            EntityData<PlayerEntity> oldData = data;
            // Write with the old instance, read into the new player's own EntityData
            oldData.writeNBT(nbt);
            EntityData<PlayerEntity> newData = getOrCreate(newPlayer);
            newData.readNBT(nbt);
        }
    }

    /** Entity#writeNbt */
    public static void onWriteNBT(Entity entity, NbtCompound nbt) {
        if (!_baked || !needEntityDataFor(entity.getClass())) return;
        getOrCreate(entity).writeNBT(nbt);
    }

    /** Entity#readNbt */
    public static void onReadNBT(Entity entity, NbtCompound nbt) {
        if (!_baked || !needEntityDataFor(entity.getClass())) return;
        if (nbt.contains(ID)) {
            getOrCreate(entity).readNBT(nbt);
        }
    }

    static final NetS11nAdaptor<EntityData> adaptor = new NetS11nAdaptor<EntityData>() {
        @Override
        public void write(ByteBuf buf, EntityData obj) {
            NetworkS11n.serializeWithHint(buf, obj.getEntity(), Entity.class);
        }

        @Override
        public EntityData read(ByteBuf buf) throws ContextException {
            Entity living = NetworkS11n.deserializeWithHint(buf, Entity.class);
            if (living != null) {
                EntityData ret = EntityData.get(living);
                if (ret == null) {
                    throw new ContextException("Entity has no EntityData");
                }
                return ret;
            } else {
                throw new ContextException("Entity not found");
            }
        }
    };

    static final NetS11nAdaptor<DataPart> partAdaptor = new NetS11nAdaptor<DataPart>() {
        @Override
        public void write(ByteBuf buf, DataPart obj) {
            NetworkS11n.serializeWithHint(buf, obj.getData(), EntityData.class);
            buf.writeByte(getNetworkID(obj.getClass()));
        }

        @Override
        public DataPart read(ByteBuf buf) throws ContextException {
            EntityData data = NetworkS11n.deserializeWithHint(buf, EntityData.class);
            if (data == null) {
                throw new ContextException("EntityData not found");
            }
            DataPart ret = data.getPartNonCreate(getTypeFromID(buf.readByte()));
            if (ret == null) {
                throw new ContextException("DataPart not present");
            }
            return ret;
        }
    };

    static class RegData {
        Class<? extends DataPart<?>> type;
        EnumSet<Side> sides;
        Predicate<Class<? extends Entity>> pred;

        byte networkID; // Only useful if created in both sides

        public boolean isApplicable(Entity ent) {
            final Side runtimeSide = ent.getWorld() != null ?
                    (ent.getWorld().isClient ? Side.CLIENT : Side.SERVER) : SideUtils.getRuntimeSide();
            return sides.contains(runtimeSide) && pred.test(ent.getClass());
        }
    }

}
