/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.s11n.network;

import cn.lambdalib2.s11n.SerializationHelper;
import cn.lambdalib2.s11n.SerializeDynamic;
import cn.lambdalib2.s11n.SerializeNullable;
import cn.lambdalib2.util.Debug;
import cn.lambdalib2.util.SideUtils;
import com.google.common.base.Preconditions;
import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.google.common.collect.Lists;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.*;
import java.util.Map.Entry;
import java.util.function.Supplier;

/**
 * Port of LambdaLib2 NetworkS11n: recursive serialization on netty {@link ByteBuf}.
 * <p>
 * Differences with the original (needed because there is no classpath scanning in the port):
 * <ul>
 *     <li>Types are identified by the hash of their class name, like the original. If a type (and none of its
 *     superclasses) has been registered, its class name is written instead ({@link #IDX_NAMED}) and the receiver
 *     registers it lazily.</li>
 *     <li>Dimension ints are replaced by world identifiers.</li>
 * </ul>
 */
public class NetworkS11n {

    private static final SerializationHelper serHelper = new SerializationHelper();
    private static final int IDX_NULL = -1, IDX_ARRAY = -2, IDX_NAMED = -3;
    private static final BiMap<Integer, Class<?>> serTypesHashLookup = HashBiMap.create();

    private static final Map<Class<?>, NetS11nAdaptor> adaptors = new HashMap<>();
    private static final Map<Class, Supplier> suppliers = new HashMap<>();
    private static final Map<Class, List<Field>> fieldCache = new HashMap<>();

    private static final byte MAGIC = 0x47;

    // default s11n types
    static {
        { // Byte
            NetS11nAdaptor<Byte> adp = new NetS11nAdaptor<Byte>() {
                public void write(ByteBuf buf, Byte value) {
                    buf.writeByte(value);
                }

                public Byte read(ByteBuf buf) {
                    return buf.readByte();
                }
            };
            addDirect(byte.class, adp);
            addDirect(Byte.class, adp);
        }
        { // Short
            NetS11nAdaptor<Short> adp = new NetS11nAdaptor<Short>() {
                public void write(ByteBuf buf, Short value) {
                    buf.writeShort(value);
                }

                public Short read(ByteBuf buf) {
                    return buf.readShort();
                }
            };
            addDirect(short.class, adp);
            addDirect(Short.class, adp);
        }
        { // Int
            NetS11nAdaptor<Integer> adp = new NetS11nAdaptor<Integer>() {
                public void write(ByteBuf buf, Integer value) {
                    buf.writeInt(value);
                }

                public Integer read(ByteBuf buf) {
                    return buf.readInt();
                }
            };
            addDirect(int.class, adp);
            addDirect(Integer.class, adp);
        }
        { // Long (not in the original, used by a few ported data structures)
            NetS11nAdaptor<Long> adp = new NetS11nAdaptor<Long>() {
                public void write(ByteBuf buf, Long value) {
                    buf.writeLong(value);
                }

                public Long read(ByteBuf buf) {
                    return buf.readLong();
                }
            };
            addDirect(long.class, adp);
            addDirect(Long.class, adp);
        }
        { // Float
            NetS11nAdaptor<Float> adp = new NetS11nAdaptor<Float>() {
                @Override
                public void write(ByteBuf buf, Float obj) {
                    buf.writeFloat(obj);
                }

                @Override
                public Float read(ByteBuf buf) {
                    return buf.readFloat();
                }
            };
            addDirect(float.class, adp);
            addDirect(Float.class, adp);
        }
        { // Double
            NetS11nAdaptor<Double> adp = new NetS11nAdaptor<Double>() {
                @Override
                public void write(ByteBuf buf, Double obj) {
                    buf.writeDouble(obj);
                }

                @Override
                public Double read(ByteBuf buf) {
                    return buf.readDouble();
                }
            };
            addDirect(double.class, adp);
            addDirect(Double.class, adp);
        }
        { // Boolean
            NetS11nAdaptor<Boolean> adp = new NetS11nAdaptor<Boolean>() {
                @Override
                public void write(ByteBuf buf, Boolean obj) {
                    buf.writeBoolean(obj);
                }

                @Override
                public Boolean read(ByteBuf buf) throws ContextException {
                    return buf.readBoolean();
                }
            };
            addDirect(boolean.class, adp);
            addDirect(Boolean.class, adp);
        }

        addDirect(String.class, new NetS11nAdaptor<String>() {
            @Override
            public void write(ByteBuf buf, String obj) {
                ByteBufUtils.writeUTF8String(buf, obj);
            }

            @Override
            public String read(ByteBuf buf) {
                return ByteBufUtils.readUTF8String(buf);
            }
        });

        addDirect(ByteBuf.class, new NetS11nAdaptor<ByteBuf>() {
            @Override
            public void write(ByteBuf buf, ByteBuf obj) {
                // Length-prefixed (the original relied on the buffer being the last parameter)
                ByteBuf dup = obj.duplicate();
                buf.writeInt(dup.readableBytes());
                buf.writeBytes(dup, dup.readableBytes());
            }

            @Override
            public ByteBuf read(ByteBuf buf) throws ContextException {
                int len = buf.readInt();
                ByteBuf buf2 = Unpooled.buffer(len);
                buf.readBytes(buf2, len);
                return buf2;
            }
        });

        addDirect(Identifier.class, new NetS11nAdaptor<Identifier>() {
            @Override
            public void write(ByteBuf buf, Identifier obj) {
                ByteBufUtils.writeUTF8String(buf, obj.toString());
            }

            @Override
            public Identifier read(ByteBuf buf) throws ContextException {
                return Identifier.of(ByteBufUtils.readUTF8String(buf));
            }
        });

        // Meta: Class
        addDirect(Class.class, new NetS11nAdaptor<Class>() {
            @Override
            public void write(ByteBuf buf, Class obj) {
                ByteBufUtils.writeUTF8String(buf, obj.getName());
            }

            @Override
            public Class read(ByteBuf buf) throws ContextException {
                String name = ByteBufUtils.readUTF8String(buf);
                try {
                    return Class.forName(name);
                } catch (ClassNotFoundException e) {
                    throw new ContextException("No such class " + name);
                }
            }
        });

        // Basic collection types
        addDirect(List.class, new NetS11nAdaptor<List>() {
            @Override
            public void write(ByteBuf buf, List obj) {
                _check(obj.size() <= Byte.MAX_VALUE, "Too many objects to serialize");

                buf.writeByte(obj.size());
                for (Object elem : obj) {
                    serialize(buf, elem, true);
                }
            }

            @Override
            public List read(ByteBuf buf) {
                ArrayList<Object> ret = new ArrayList<>();
                int size = buf.readByte();
                for (int i = 0; i < size; ++i) {
                    ret.add(deserialize(buf));
                }
                return ret;
            }
        });
        addDirect(Map.class, new NetS11nAdaptor<Map>() {
            @Override
            public void write(ByteBuf buf, Map obj) {
                _check(obj.size() <= Byte.MAX_VALUE, "Too many objects to serialize");

                buf.writeByte(obj.size());
                final Set<Entry> set = obj.entrySet();
                for (Entry e : set) {
                    serialize(buf, e.getKey(), false);
                    serialize(buf, e.getValue(), true);
                }
            }

            @Override
            public Map read(ByteBuf buf) {
                HashMap<Object, Object> ret = new HashMap<>();
                int size = buf.readByte();
                for (int i = 0; i < size; ++i) {
                    ret.put(deserialize(buf), deserialize(buf));
                }
                return ret;
            }
        });
        addDirect(Set.class, new NetS11nAdaptor<Set>() {
            @Override
            public void write(ByteBuf buf, Set obj) {
                Preconditions.checkArgument(obj.size() < Short.MAX_VALUE, "Too many objects to serialize");

                buf.writeShort(obj.size());

                for (Object o : obj) {
                    serialize(buf, o, false);
                }
            }

            @Override
            public Set read(ByteBuf buf) throws ContextException {
                int size = buf.readShort();
                Set<Object> ret = new HashSet<>();

                while (size-- > 0) {
                    ret.add(deserialize(buf));
                }

                return ret;
            }
        });
        addDirect(BitSet.class, new NetS11nAdaptor<BitSet>() {
            @Override
            public void write(ByteBuf buf, BitSet obj) {
                byte[] bytes = obj.toByteArray();
                _check(bytes.length <= Byte.MAX_VALUE, "Too many bytes to write");
                buf.writeByte(bytes.length);
                buf.writeBytes(obj.toByteArray());
            }

            @Override
            public BitSet read(ByteBuf buf) {
                int readBytes = buf.readByte();
                byte[] bytes = ByteBufUtil.getBytes(buf.readBytes(readBytes));
                return BitSet.valueOf(bytes);
            }
        });

        // MC types
        addDirect(NbtCompound.class, new NetS11nAdaptor<NbtCompound>() {
            @Override
            public void write(ByteBuf buf, NbtCompound obj) {
                ByteBufUtils.writeTag(buf, obj);
            }

            @Override
            public NbtCompound read(ByteBuf buf) {
                return ByteBufUtils.readTag(buf);
            }
        });
        addDirect(Entity.class, new NetS11nAdaptor<Entity>() {
            @Override
            public void write(ByteBuf buf, Entity obj) {
                ByteBufUtils.writeUTF8String(buf, obj.getWorld().getRegistryKey().getValue().toString());
                // note: only support EnderDragon parts
                if (obj instanceof EnderDragonPart part) {
                    buf.writeInt(part.owner.getId());
                    buf.writeInt(obj.getId());
                } else if (obj instanceof EnderDragonEntity) {
                    buf.writeInt(obj.getId());
                    buf.writeInt(0);
                } else {
                    buf.writeInt(obj.getId());
                }
            }

            @Override
            public Entity read(ByteBuf buf) {
                if (SideUtils.isClient() && SideUtils.getThePlayer() == null) {
                    throw new ContextException("Client player hasn't been setup yet");
                }

                World wrld = SideUtils.getWorld(Identifier.of(ByteBufUtils.readUTF8String(buf)));
                if (wrld == null) {
                    throw new ContextException("Invalid world");
                } else {
                    int entityId = buf.readInt();
                    Entity ret = wrld.getEntityById(entityId);
                    if (ret == null) {
                        throw new ContextException("No entity with such ID");
                    } else {
                        if (ret instanceof EnderDragonEntity dragon) {
                            int partEntityId = buf.readInt();
                            if (partEntityId != 0) {
                                for (EnderDragonPart part : dragon.getBodyParts()) {
                                    if (part.getId() == partEntityId) {
                                        return part;
                                    }
                                }
                            }
                        }
                        return ret;
                    }
                }
            }
        });
        addDirect(World.class, new NetS11nAdaptor<World>() {
            @Override
            public void write(ByteBuf buf, World obj) {
                ByteBufUtils.writeUTF8String(buf, obj.getRegistryKey().getValue().toString());
            }

            @Override
            public World read(ByteBuf buf) throws ContextException {
                World wrld = SideUtils.getWorld(Identifier.of(ByteBufUtils.readUTF8String(buf)));
                if (wrld == null) {
                    throw new ContextException("invalid world");
                } else {
                    return wrld;
                }
            }
        });
        addDirect(BlockEntity.class, new NetS11nAdaptor<BlockEntity>() {
            @Override
            public void write(ByteBuf buf, BlockEntity obj) {
                serializeWithHint(buf, obj.getWorld(), World.class);

                buf.writeInt(obj.getPos().getX());
                buf.writeInt(obj.getPos().getY());
                buf.writeInt(obj.getPos().getZ());
            }

            @Override
            public BlockEntity read(ByteBuf buf) throws ContextException {
                World world = deserializeWithHint(buf, World.class);

                BlockPos pos = new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());

                BlockEntity tileEntity = world.getBlockEntity(pos);

                if (tileEntity == null) {
                    throw new ContextException("No such TileEntity is present");
                } else {
                    return tileEntity;
                }
            }
        });
        addDirect(BlockPos.class, new NetS11nAdaptor<BlockPos>() {
            @Override
            public void write(ByteBuf buf, BlockPos obj) {
                buf.writeInt(obj.getX());
                buf.writeInt(obj.getY());
                buf.writeInt(obj.getZ());
            }

            @Override
            public BlockPos read(ByteBuf buf) throws ContextException {
                return new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());
            }
        });
        addDirect(Vec3d.class, new NetS11nAdaptor<Vec3d>() {
            @Override
            public void write(ByteBuf buf, Vec3d obj) {
                buf.writeDouble(obj.x);
                buf.writeDouble(obj.y);
                buf.writeDouble(obj.z);
            }

            @Override
            public Vec3d read(ByteBuf buf) throws ContextException {
                return new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            }
        });
        addDirect(ItemStack.class, new NetS11nAdaptor<ItemStack>() {
            @Override
            public void write(ByteBuf buf, ItemStack obj) {
                RegistryWrapper.WrapperLookup registries = SideUtils.getRegistries();
                NbtElement tag = obj.encodeAllowEmpty(registries);
                serializeWithHint(buf, (NbtCompound) tag, NbtCompound.class);
            }

            @Override
            public ItemStack read(ByteBuf buf) throws ContextException {
                NbtCompound tag = deserializeWithHint(buf, NbtCompound.class);
                return ItemStack.fromNbtOrEmpty(SideUtils.getRegistries(), tag);
            }
        });
    }

    private NetworkS11n() {
    }

    public static <T> void addDirect(Class<T> type, NetS11nAdaptor<? super T> adaptor) {
        register(type);
        adaptors.put(type, adaptor);
        serHelper.regS11nType(type);
    }

    @SuppressWarnings("unchecked")
    public static <T> void addDirectInstance(T instance) {
        register(instance.getClass());
        addDirect((Class<T>) instance.getClass(), new NetS11nAdaptor<T>() {
            @Override
            public void write(ByteBuf buf, T obj) {
            }

            @Override
            public T read(ByteBuf buf) throws ContextException {
                return instance;
            }
        });
    }

    public static <T> void addSupplier(Class<T> type, Supplier<? extends T> supplier) {
        suppliers.put(type, supplier);
    }

    /**
     * Registers an object for network s11n. The id table is used in both C and S to reduce data redundancy, so
     * registration in both sides must be kept consistent.
     */
    public static synchronized void register(Class<?> type) {
        if (!serTypesHashLookup.containsKey(type.getName().hashCode())) {
            serTypesHashLookup.put(type.getName().hashCode(), type);
            serHelper.regS11nType(type);
        }

        if (serTypesHashLookup.size() > Short.MAX_VALUE) {
            throw new RuntimeException("Too many objects registered for network serialization...");
        }
    }

    private static void writeTypeIndex(ByteBuf buf, Class type) {
        buf.writeByte(MAGIC);
        if (type.isArray()) {
            buf.writeInt(IDX_ARRAY);
            writeTypeIndex(buf, type.getComponentType());
        } else {
            int idx = typeIndex(type);
            if (idx == -1) {
                // Not registered: write the class name, the receiver will register it lazily.
                buf.writeInt(IDX_NAMED);
                ByteBufUtils.writeUTF8String(buf, type.getName());
            } else {
                buf.writeInt(idx);
            }
        }
    }

    private static Class readTypeIndex(ByteBuf buf) {
        Debug.assert2(buf.readByte() == MAGIC, buf::toString);
        int idx = buf.readInt();
        if (idx == IDX_NULL) {
            return null;
        } else if (idx == IDX_ARRAY) {
            return getArrayClass(readTypeIndex(buf));
        } else if (idx == IDX_NAMED) {
            String name = ByteBufUtils.readUTF8String(buf);
            try {
                Class<?> ret = Class.forName(name);
                register(ret);
                return ret;
            } catch (ClassNotFoundException e) {
                throw new RuntimeException("No class named " + name, e);
            }
        } else {
            Class ret;
            synchronized (NetworkS11n.class) {
                ret = serTypesHashLookup.get(idx);
            }
            Debug.assertNotNull(ret, () -> "No class registered for hash " + idx);
            return ret;
        }
    }

    private static <T> Class getArrayClass(Class<T> component) {
        return Array.newInstance(component, 0).getClass();
    }

    /**
     * Serializes a object.
     *
     * @param buf      The buffer to serialize the object into
     * @param obj      The object to be serialized
     * @param nullable if paramterer is allowed to be <code>null</code>
     * @throws RuntimeException if serialization failed
     */
    @SuppressWarnings("unchecked")
    public static void serialize(ByteBuf buf, Object obj, boolean nullable) {
        if (obj == null) {
            if (nullable) {
                buf.writeByte(MAGIC);
                buf.writeInt(IDX_NULL);
            } else {
                throw new NullPointerException("Trying to serialize a null object where it's not accepted");
            }
        } else {
            Class type = obj.getClass();
            writeTypeIndex(buf, type);
            serializeWithHint(buf, obj, type);
        }
    }

    /**
     * serialize an object without writing the object type index into the buffer. Used to reduce data redundancy.
     * Use {@link #deserializeWithHint} with the same signature to recover the object.
     */
    @SuppressWarnings("unchecked")
    public static <T> void serializeWithHint(ByteBuf buf, T obj, Class<? super T> type) {
        _check(obj != null, "Hintted serialization doesn't take null");

        NetS11nAdaptor<? super T> adaptor = (NetS11nAdaptor) _adaptor(type);
        if (adaptor != null) { // Serialize direct types
            adaptor.write(buf, obj);
        } else if (type.isEnum()) { // Serialize enum
            buf.writeByte(((Enum) obj).ordinal());
        } else if (type.isArray()) { // Serialize array
            int length = Array.getLength(obj);
            Preconditions.checkArgument(length < Short.MAX_VALUE, "Array too large");

            buf.writeShort(length);
            for (int i = 0; i < length; ++i) {
                serialize(buf, Array.get(obj, i), true);
            }
        } else { // Serialize recursive types
            serializeRecursively(buf, obj, type);
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> void serializeRecursively(ByteBuf buf, T obj, Class<? super T> type) {
        final List<Field> fields = _sortedFields(type);
        try {
            for (Field f : fields) {
                Object sub = f.get(obj);
                if (_needsTypeIndex(f)) {
                    boolean subNullable = f.isAnnotationPresent(SerializeNullable.class);
                    serialize(buf, sub, subNullable);
                } else {
                    serializeWithHint(buf, sub, (Class) f.getType());
                }
            }
        } catch (IllegalArgumentException | IllegalAccessException e) {
            throw new RuntimeException("Error serializing object " + obj, e);
        }
    }

    /**
     * Deserializes a object from given buf.
     *
     * @return The deserialized object. Could be null.
     * @throws ContextException if deserialization is interrupted.
     * @throws RuntimeException if deserialization failed non-trivially.
     */
    @SuppressWarnings("unchecked")
    public static <T> T deserialize(ByteBuf buf) {
        Class type = readTypeIndex(buf);

        if (type == null) {
            return null;
        } else {
            Class<T> type2 = (Class<T>) type;
            return deserializeWithHint(buf, type2);
        }
    }

    /**
     * Deserialize an object with given type hint.
     */
    @SuppressWarnings("unchecked")
    public static <T, U extends T> T deserializeWithHint(ByteBuf buf, Class<U> type) {
        NetS11nAdaptor<? super U> adaptor = (NetS11nAdaptor) _adaptor(type);
        if (adaptor != null) {
            return (T) adaptor.read(buf);
        } else if (type.isArray()) { // Deserialize array
            int size = buf.readShort();
            Class componentType = type.getComponentType();

            Object ret = Array.newInstance(componentType, size);
            for (int i = 0; i < size; ++i) {
                Array.set(ret, i, deserialize(buf));
            }

            return (T) ret;
        } else if (type.isEnum()) { // Deserialize enum
            return type.getEnumConstants()[buf.readByte()];
        } else { // Recursive deserialization
            return deserializeRecursively(buf, type);
        }
    }

    public static <T, U extends T> T deserializeRecursively(ByteBuf buf, Class<U> type) {
        try {
            T instance = instantiate(type);
            deserializeRecursivelyInto(buf, instance, type);
            return instance;
        } catch (ContextException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new RuntimeException("Error deserializing type " + type, e);
        }
    }

    public static <T, U extends T> void deserializeRecursivelyInto(ByteBuf buf, T instance, Class<U> type) {
        for (Field f : _sortedFields(type)) {
            // Both nullable and porlymorphic s11n needs type index.
            Object sub;
            if (_needsTypeIndex(f)) {
                sub = deserialize(buf);
            } else {
                sub = deserializeWithHint(buf, f.getType());
            }

            try {
                f.set(instance, sub);
            } catch (IllegalArgumentException | IllegalAccessException exc) {
                throw new RuntimeException("Type mismatch in net s11n: expecting " +
                        f.getType() + ", found " + (sub != null ? sub.getClass() : "NULL"));
            }
        }
    }

    private static synchronized int typeIndex(Class<?> type) {
        Class<?> cur = type;
        while (cur != null) {
            Integer hash = serTypesHashLookup.inverse().get(cur);
            if (hash != null)
                return hash;
            cur = cur.getSuperclass();
        }
        return -1;
    }

    private static synchronized List<Field> _sortedFields(Class<?> type) {
        List<Field> ret = fieldCache.get(type);
        if (ret == null) {
            ret = Lists.newArrayList(serHelper.getExposedFields(type));
            // Sort to preserve s11n order
            ret.sort(Comparator.comparing(Field::getName));
            fieldCache.put(type, ret);
        }

        return ret;
    }

    private static boolean _needsTypeIndex(Field f) {
        return f.isAnnotationPresent(SerializeDynamic.class) ||
                f.isAnnotationPresent(SerializeNullable.class);
    }

    @SuppressWarnings("unchecked")
    private static <T> NetS11nAdaptor<? super T> _adaptor(Class<T> topClass) {
        Class<? super T> cur = topClass;
        NetS11nAdaptor<? super T> ret;
        while (cur != null) {
            ret = adaptors.get(cur);
            if (ret != null) {
                return ret;
            }
            cur = cur.getSuperclass();
        }

        for (Class<?> itf : topClass.getInterfaces()) {
            ret = adaptors.get(itf);
            if (ret != null) {
                return ret;
            }
        }

        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T> T instantiate(Class<T> type) {
        if (suppliers.containsKey(type)) {
            return (T) suppliers.get(type).get();
        }
        try {
            Constructor<T> ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    private static void _check(boolean pred, String errmsg) {
        if (!pred) {
            throw new RuntimeException(errmsg);
        }
    }

    public interface NetS11nAdaptor<T> {

        /**
         * Write the object to given ByteBuf.
         */
        void write(ByteBuf buf, T obj);

        /**
         * Read the object from given ByteBuf, MUST NOT BE NULL
         * @throws ContextException if the object can't be recovered at this time
         */
        T read(ByteBuf buf) throws ContextException;

    }

    /**
     * Thrown when the object can't be retrieved, because it can't be found in that runtime(context).
     */
    public static class ContextException extends RuntimeException {
        public ContextException(String msg) {
            super(msg);
        }
    }

}
