/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.s11n.network;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/**
 * Port of LambdaLib2 TargetPoints: helper to convert objects into {@link TargetPoint}.
 */
public class TargetPoints {

    public static final double DEFAULT_RANGE = 16;

    private static Map<Class<?>, TargetPointConverter> converters = new HashMap<>();

    static {
        addConverter(TargetPoint.class, new TargetPointConverter<TargetPoint>() {
            @Override
            public TargetPoint convert(TargetPoint object, double range) {
                return object;
            }
        });

        addConverter(Entity.class, new TargetPointConverter<Entity>() {
            @Override
            public TargetPoint convert(Entity object, double range) {
                if (range == -1)
                    range = DEFAULT_RANGE;
                return new TargetPoint(object.getWorld().getRegistryKey().getValue(),
                        object.getX(), object.getY(), object.getZ(), range);
            }
        });

        addConverter(BlockEntity.class, new TargetPointConverter<BlockEntity>() {
            @Override
            public TargetPoint convert(BlockEntity object, double range) {
                if (range == -1)
                    range = DEFAULT_RANGE;
                return new TargetPoint(object.getWorld().getRegistryKey().getValue(),
                        object.getPos().getX() + 0.5, object.getPos().getY() + 0.5, object.getPos().getZ() + 0.5, range);
            }
        });
    }

    public static void addConverter(Class<?> klass, TargetPointConverter conv) {
        if (converters.containsKey(klass)) {
            throw new RuntimeException("Cannot add multiple TargetPointConverter for class " + klass);
        }
        converters.put(klass, conv);
    }

    public static TargetPointConverter findConverter(Object obj) {
        Class klass = obj.getClass();
        TargetPointConverter conv;
        while (klass != null) {
            if ((conv = converters.get(klass)) != null)
                return conv;
            klass = klass.getSuperclass();
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public static TargetPoint convert(Object obj, double range) {
        TargetPointConverter conv = findConverter(obj);
        if (conv == null) {
            throw new UnsupportedOperationException("Didn't find TargetPoint converter for " + obj);
        }
        return conv.convert(obj, range);
    }

    public interface TargetPointConverter<T> {
        TargetPoint convert(T object, double range);
    }

}
