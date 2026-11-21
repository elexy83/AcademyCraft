package cn.lambdalib2.s11n.nbt;

import cn.lambdalib2.s11n.SerializationHelper;
import cn.lambdalib2.s11n.SerializeDynamic;
import cn.lambdalib2.util.Debug;
import com.google.common.base.Preconditions;
import net.minecraft.nbt.*;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.*;
import java.util.Map.Entry;
import java.util.function.Supplier;

/**
 * Port of LambdaLib2 NBTS11n: handles NBT serialization (same tag layout as the original).
 *
 * @author WeAthFolD
 */
public class NBTS11n {

    private static final BaseSerializer<NbtByte, Enum> enumSer = new BaseSerializer<NbtByte, Enum>() {
        @Override
        public NbtByte write(Enum value) {
            Preconditions.checkArgument(value.ordinal() < Byte.MAX_VALUE);
            return NbtByte.of((byte) value.ordinal());
        }

        @Override
        public Enum read(NbtByte tag, Class<? extends Enum> type) {
            return type.getEnumConstants()[tag.byteValue()];
        }
    };
    private static final SerializationHelper helper = new SerializationHelper();
    private static final Map<Class, BaseSerializer> baseSerializerMap = new HashMap<>();
    private static final Map<Class, CompoundSerializer> compoundSerializerMap = new HashMap<>();
    private static final Map<Class, Supplier<?>> supplierMap = new HashMap<>();

    static {
        {
            BaseSerializer<NbtByte, Byte> ser = new BaseSerializer<NbtByte, Byte>() {
                @Override
                public NbtByte write(Byte value) {
                    return NbtByte.of(value);
                }

                @Override
                public Byte read(NbtByte tag, Class<? extends Byte> type) {
                    return tag.byteValue();
                }
            };
            addBase(byte.class, ser);
            addBase(Byte.class, ser);
        }
        {
            BaseSerializer<NbtShort, Short> ser = new BaseSerializer<NbtShort, Short>() {
                @Override
                public NbtShort write(Short value) {
                    return NbtShort.of(value);
                }

                @Override
                public Short read(NbtShort tag, Class<? extends Short> type) {
                    return tag.shortValue();
                }
            };
            addBase(short.class, ser);
            addBase(Short.class, ser);
        }
        {
            BaseSerializer<NbtInt, Integer> ser = new BaseSerializer<NbtInt, Integer>() {
                @Override
                public NbtInt write(Integer value) {
                    return NbtInt.of(value);
                }

                @Override
                public Integer read(NbtInt tag, Class<? extends Integer> type) {
                    return tag.intValue();
                }
            };
            addBase(int.class, ser);
            addBase(Integer.class, ser);
        }
        {
            BaseSerializer<NbtFloat, Float> ser = new BaseSerializer<NbtFloat, Float>() {
                @Override
                public NbtFloat write(Float value) {
                    return NbtFloat.of(value);
                }

                @Override
                public Float read(NbtFloat tag, Class<? extends Float> type) {
                    return tag.floatValue();
                }
            };
            addBase(float.class, ser);
            addBase(Float.class, ser);
        }
        {
            BaseSerializer<NbtDouble, Double> ser = new BaseSerializer<NbtDouble, Double>() {
                @Override
                public NbtDouble write(Double value) {
                    return NbtDouble.of(value);
                }

                @Override
                public Double read(NbtDouble tag, Class<? extends Double> type) {
                    return tag.doubleValue();
                }
            };
            addBase(double.class, ser);
            addBase(Double.class, ser);
        }
        {
            BaseSerializer<NbtLong, Long> ser = new BaseSerializer<NbtLong, Long>() {
                @Override
                public NbtLong write(Long value) {
                    return NbtLong.of(value);
                }

                @Override
                public Long read(NbtLong tag, Class<? extends Long> type) {
                    return tag.longValue();
                }
            };
            addBase(long.class, ser);
            addBase(Long.class, ser);
        }
        {
            BaseSerializer<NbtByte, Boolean> ser = new BaseSerializer<NbtByte, Boolean>() {
                @Override
                public NbtByte write(Boolean value) {
                    return NbtByte.of((byte) (value ? 1 : 0));
                }

                @Override
                public Boolean read(NbtByte tag, Class<? extends Boolean> type) {
                    return tag.byteValue() != 0;
                }
            };
            addBase(boolean.class, ser);
            addBase(Boolean.class, ser);
        }
        {
            BaseSerializer<NbtByteArray, byte[]> ser = new BaseSerializer<NbtByteArray, byte[]>() {
                @Override
                public NbtByteArray write(byte[] value) {
                    return new NbtByteArray(value);
                }

                @Override
                public byte[] read(NbtByteArray tag, Class<? extends byte[]> type) {
                    return tag.getByteArray();
                }
            };
            addBase(byte[].class, ser);
        }
        {
            BaseSerializer<NbtIntArray, int[]> ser = new BaseSerializer<NbtIntArray, int[]>() {
                @Override
                public NbtIntArray write(int[] value) {
                    return new NbtIntArray(value);
                }

                @Override
                public int[] read(NbtIntArray tag, Class<? extends int[]> type) {
                    return tag.getIntArray();
                }
            };
            addBase(int[].class, ser);
        }
        {
            BaseSerializer<NbtString, String> ser = new BaseSerializer<NbtString, String>() {
                @Override
                public NbtString write(String value) {
                    return NbtString.of(value);
                }

                @Override
                public String read(NbtString tag, Class<? extends String> type) {
                    return tag.asString();
                }
            };
            addBase(String.class, ser);
        }
        {
            CompoundSerializer<NbtCompound> ser = new CompoundSerializer<NbtCompound>() {
                @Override
                public void write(NbtCompound tag, NbtCompound value) {
                    move(value, tag);
                }

                @Override
                public void read(NbtCompound tag, NbtCompound value) {
                    move(tag, value);
                }

                private void move(NbtCompound from, NbtCompound to) {
                    for (String id : new ArrayList<>(from.getKeys())) {
                        to.put(id, from.get(id));
                    }
                }
            };
            addCompound(NbtCompound.class, ser);
        }
        { // Collection
            addSupplier(Collection.class, ArrayList::new);
            addSupplier(List.class, ArrayList::new);
            addSupplier(Set.class, HashSet::new);
            CompoundSerializer<Collection> ser = new CompoundSerializer<Collection>() {
                @Override
                public void write(NbtCompound tag, Collection value) {
                    NbtList ret = new NbtList();

                    for (Object obj : value) {
                        ret.add(writeDynamic(obj));
                    }

                    tag.put("l", ret);
                }

                @Override
                @SuppressWarnings("unchecked")
                public void read(NbtCompound tag_, Collection value) {
                    value.clear();

                    NbtList tag = (NbtList) tag_.get("l");
                    for (int i = 0; i < tag.size(); ++i) {
                        value.add(readDynamic(tag.getCompound(i)));
                    }
                }
            };
            addCompound(Collection.class, ser);
        }
        { // Map
            addSupplier(Map.class, HashMap::new);
            CompoundSerializer<Map<?, ?>> ser = new CompoundSerializer<Map<?, ?>>() {
                @Override
                public void write(NbtCompound tag, Map<?, ?> value) {
                    NbtList ret = new NbtList();

                    for (Entry ent : value.entrySet()) {
                        NbtCompound kvpair = new NbtCompound();
                        kvpair.put("k", writeDynamic(ent.getKey()));
                        kvpair.put("v", writeDynamic(ent.getValue()));

                        ret.add(kvpair);
                    }

                    tag.put("l", ret);
                }

                @Override
                @SuppressWarnings("unchecked")
                public void read(NbtCompound tag_, Map<?, ?> map) {
                    map.clear();

                    Map erasedMap = map;
                    NbtList tag = (NbtList) tag_.get("l");

                    for (int i = 0; i < tag.size(); ++i) {
                        NbtCompound tag2 = tag.getCompound(i);

                        Object key = readDynamic(tag2.getCompound("k"));
                        Object value = readDynamic(tag2.getCompound("v"));

                        erasedMap.put(key, value);
                    }
                }
            };
            addCompound(Map.class, (CompoundSerializer) ser);
        }
        {
            addBase(BitSet.class, new BaseSerializer<NbtElement, BitSet>() {
                @Override
                public NbtElement write(BitSet value) {
                    return new NbtByteArray(value.toByteArray());
                }

                @Override
                public BitSet read(NbtElement tag, Class<? extends BitSet> type) {
                    return BitSet.valueOf(((NbtByteArray) tag).getByteArray());
                }
            });
        }

    }

    /**
     * Writes the object to given {@link NbtCompound}.
     * If the object is recursive (no custom helper that handles obj has been added via
     * {@link #addCompound(Class, CompoundSerializer)}, fields according to the rules of core API will be written.
     * Otherwise, the custom helper will be used to write the object.
     */
    @SuppressWarnings("unchecked")
    public static void write(NbtCompound tag, Object obj) {
        Preconditions.checkNotNull(obj);

        final Class<?> type = obj.getClass();
        CompoundSerializer serializer = _compound(type);
        if (serializer != null) {
            serializer.write(tag, obj);
        } else { // recursive
            List<Field> fields = helper.getExposedFields(type);
            for (Field f : fields) {
                try {
                    String fieldName = f.getName();
                    Object value = f.get(obj);
                    if (value != null) {
                        if (f.isAnnotationPresent(SerializeDynamic.class)) {
                            tag.put(fieldName, writeDynamic(value));
                        } else {
                            tag.put(fieldName, writeBase(value));
                        }
                    }
                } catch (IllegalAccessException | IllegalArgumentException ex) {
                    Debug.error("Error writing field " + f + " in object " + obj);
                }
            }
        }
    }

    /**
     * Reads the object from given {@link NbtCompound}
     */
    @SuppressWarnings("unchecked")
    public static void read(NbtCompound tag, Object obj) {
        Preconditions.checkNotNull(obj);

        final Class<?> type = obj.getClass();
        CompoundSerializer serializer = _compound(type);
        if (serializer != null) {
            serializer.read(tag, obj);
        } else { // recursive
            List<Field> fields = helper.getExposedFields(type);
            for (Field f : fields) {
                try {
                    String fieldName = f.getName();
                    NbtElement base = tag.get(fieldName);
                    if (base != null) {
                        if (f.isAnnotationPresent(SerializeDynamic.class)) {
                            f.set(obj, readDynamic((NbtCompound) base));
                        } else {
                            f.set(obj, readBase(base, f.getType()));
                        }
                    }
                } catch (IllegalAccessException |
                        RuntimeException ex) {
                    Debug.error("Error reading field " + f + " in object " + obj, ex);
                }
            }
        }
    }

    public static NbtElement writeBase(Object obj) {
        return writeBase(obj, obj.getClass());
    }

    @SuppressWarnings("unchecked")
    public static NbtElement writeBase(Object obj, Class<?> type) {
        Preconditions.checkNotNull(obj);

        if (type.isEnum()) {
            return enumSer.write((Enum) obj);
        }

        BaseSerializer serializer = _base(type);

        if (serializer != null) {
            return serializer.write(obj);
        } else if (type.isArray()) {
            Class baseType = type.getComponentType();

            NbtCompound tag = new NbtCompound();

            int length = Array.getLength(obj);
            tag.putInt("size", length);
            for (int i = 0; i < length; ++i) {
                tag.put(String.valueOf(i), writeBase(Array.get(obj, i), baseType));
            }

            return tag;
        } else {
            NbtCompound tag = new NbtCompound();
            write(tag, obj);
            return tag;
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> T readBase(NbtElement base, Class<T> type) {
        Preconditions.checkNotNull(base);

        if (type.isEnum()) {
            return (T) enumSer.read((NbtByte) base, (Class) type);
        }

        BaseSerializer serializer = _base(type);
        if (serializer != null) {
            return (T) serializer.read(base, type);
        } else if (type.isArray()) {
            NbtCompound tag = (NbtCompound) base;
            Class baseType = type.getComponentType();
            int size = tag.getInt("size");
            Object array = Array.newInstance(baseType, size);

            for (int i = 0; i < size; ++i) {
                Array.set(array, i, readBase(tag.get(String.valueOf(i)), baseType));
            }
            return (T) array;
        } else if (base instanceof NbtCompound) {
            NbtCompound tag = (NbtCompound) base;
            T instance = instantiate(type);

            read(tag, instance);

            return instance;
        } else throw new RuntimeException("Doesn't support tag type " + base);
    }

    public static <T> void addBase(Class<T> type, BaseSerializer<?, T> serializer) {
        baseSerializerMap.put(type, serializer);
        helper.regS11nType(type);
    }

    public static <T> void addCompound(Class<T> type, CompoundSerializer<? super T> serializer) {
        compoundSerializerMap.put(type, serializer);
        helper.regS11nType(type);
    }

    public static <T> void addSupplier(Class<T> type, Supplier<? extends T> supplier) {
        supplierMap.put(type, supplier);
    }

    public static NbtCompound writeDynamic(Object obj) {
        NbtCompound tag = new NbtCompound();
        tag.putString("t", obj.getClass().getName());
        tag.put("d", writeBase(obj));

        return tag;
    }

    public static Object readDynamic(NbtCompound tag) {
        try {
            String klass = tag.getString("t");
            Class type = Class.forName(klass);
            return readBase(tag.get("d"), type);
        } catch (ClassNotFoundException ex) {
            throw new RuntimeException(ex);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T instantiate(Class<T> type) {
        if (supplierMap.containsKey(type)) {
            return (T) supplierMap.get(type).get();
        }
        try {
            Constructor<T> ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    /**
     * Make given type to be exposed in recursive s11n. Subtypes not included.
     */
    public static void regS11nType(Class<?> type) {
        helper.regS11nType(type);
    }

    @SuppressWarnings("unchecked")
    private static <T> BaseSerializer<?, T> _base(Class<T> type) {
        return baseSerializerMap.get(type);
    }

    @SuppressWarnings("unchecked")
    private static <T> CompoundSerializer<? super T> _compound(Class<T> type) {
        Class<? super T> cur = type;
        while (cur != null) {
            if (compoundSerializerMap.containsKey(cur)) {
                return compoundSerializerMap.get(cur);
            }
            cur = cur.getSuperclass();
        }
        // Interfaces
        for (Class c : type.getInterfaces()) {
            CompoundSerializer<? super T> test = _compound(c);
            if (test != null) {
                return test;
            }
        }
        return null;
    }

    public interface BaseSerializer<NBT extends NbtElement, T> {
        NBT write(T value);

        T read(NBT tag, Class<? extends T> type);
    }

    public interface CompoundSerializer<T> {
        void write(NbtCompound tag, T value);

        void read(NbtCompound tag, T value);
    }

}
