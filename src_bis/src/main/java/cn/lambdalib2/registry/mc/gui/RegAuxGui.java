package cn.lambdalib2.registry.mc.gui;

import cn.lambdalib2.auxgui.AuxGui;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Port of LambdaLib2 RegAuxGui (client only). Without classpath scanning, annotated classes (or classes holding
 * annotated static fields) are passed to {@link Impl#register(Class[])}.
 */
@Target({ElementType.TYPE, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RegAuxGui {

    final class Impl {
        private Impl() {}

        @SuppressWarnings("unchecked")
        public static void register(Class<?>... types) {
            for (Class<?> type : types) {
                for (Field f : type.getDeclaredFields()) {
                    if (f.isAnnotationPresent(RegAuxGui.class) && Modifier.isStatic(f.getModifiers())) {
                        try {
                            f.setAccessible(true);
                            AuxGui.register((AuxGui) f.get(null));
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    }
                }
                if (type.isAnnotationPresent(RegAuxGui.class)) {
                    try {
                        Constructor<AuxGui> ctor = (Constructor<AuxGui>) type.getDeclaredConstructor();
                        ctor.setAccessible(true);
                        AuxGui.register(ctor.newInstance());
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }
            }
        }
    }
}
