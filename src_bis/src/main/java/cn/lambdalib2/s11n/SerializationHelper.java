/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.s11n;

import cn.lambdalib2.s11n.SerializeStrategy.ExposeStrategy;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Port of LambdaLib2 SerializationHelper: decides which fields are exposed to recursive serialization.
 */
public class SerializationHelper {

    private final Map<Class, List<Field>> fieldCache = new ConcurrentHashMap<>();

    private final Set<Class> serializeTypes = ConcurrentHashMap.newKeySet();

    public void regS11nType(Class type) {
        serializeTypes.add(type);
    }

    public boolean isS11nType(Class<?> type) {
        return type.isEnum() ||
                type.isAnnotationPresent(SerializeType.class) ||
                serializeTypes.contains(type) ||
                serializeTypes.stream().anyMatch(c -> c.isAssignableFrom(type));
    }

    private void reg(Class... type) {
        for (Class c : type) {
            regS11nType(c);
        }
    }

    {
        reg(char.class, Character.class,
                byte.class, Byte.class,
                short.class, Short.class,
                int.class, Integer.class,
                float.class, Float.class,
                double.class, Double.class,
                boolean.class, Boolean.class,
                String.class,
                Vec3d.class,
                Identifier.class);
    }

    /**
     * Get the fields exposed in recursive serialization for the given type.
     */
    public List<Field> getExposedFields(Class<?> type) {
        return fieldCache.computeIfAbsent(type, this::buildExposedFields);
    }

    private static List<Field> getAllFieldsList(Class<?> cls) {
        List<Field> allFields = new ArrayList<>();
        Class<?> currentClass = cls;
        while (currentClass != null) {
            for (Field f : currentClass.getDeclaredFields()) {
                allFields.add(f);
            }
            currentClass = currentClass.getSuperclass();
        }
        return allFields;
    }

    private List<Field> buildExposedFields(Class<?> type) {
        return getAllFieldsList(type)
                .stream()
                .filter(f -> {
                    Class<?> declaringClass = f.getDeclaringClass();
                    SerializeStrategy anno = declaringClass.getAnnotation(SerializeStrategy.class);
                    ExposeStrategy strategy = anno == null ? ExposeStrategy.PUBLIC : anno.strategy();
                    boolean serializeAll = anno != null && anno.all();

                    if (f.isAnnotationPresent(SerializeIncluded.class)) {
                        return true;
                    } else if (f.isAnnotationPresent(SerializeExcluded.class)) {
                        return false;
                    } else {
                        if (!serializeAll && !isS11nType(f.getType())) {
                            return false;
                        } else {
                            int mod = f.getModifiers();
                            switch (strategy) {
                                case PUBLIC:
                                    return Modifier.isPublic(mod) && !Modifier.isStatic(mod) && !Modifier.isFinal(mod);
                                case ALL:
                                    return !Modifier.isStatic(mod) && !Modifier.isFinal(mod);
                                default:
                                    return false;
                            }
                        }
                    }
                })
                .peek(f -> f.setAccessible(true))
                .collect(Collectors.toList());
    }

    public SerializationHelper() {}

}
