package cn.academy.ability;

import cn.lambdalib2.util.Debug;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Registers the category in a static field to the {@link CategoryManager}.
 * Port: without classpath scanning, the classes holding the fields are given to {@link Impl#register(Class[])}
 * (RegCategoryImpl of the original).
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RegCategory {

    final class Impl {
        private Impl() {}

        /** @StateEventCallback init of the original, over the @RegCategory fields of the given classes. */
        public static void register(Class<?>... classes) {
            for (Class<?> klass : classes) {
                for (Field field : klass.getDeclaredFields()) {
                    if (!field.isAnnotationPresent(RegCategory.class))
                        continue;
                    Debug.assert2(Modifier.isStatic(field.getModifiers()), "Field must be static");
                    try {
                        field.setAccessible(true);
                        Object obj = field.get(null);
                        CategoryManager.INSTANCE.register((Category) obj);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }
            }
        }
    }

}
