package cn.academy.terminal;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface RegApp {
    int priority() default 0;

    /**
     * RegAppImpl of the original: registers the @RegApp fields by decreasing priority. Without the annotation scan,
     * the classes are given explicitly; for equal priorities their order is the one of the original scan (class name
     * order).
     */
    final class Impl {
        private Impl() {}

        /* @StateEventCallback preInit */
        public static void register(Class<?>... classes) {
            List<Field> fields = new ArrayList<>();
            for (Class<?> c : classes) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.isAnnotationPresent(RegApp.class) && Modifier.isStatic(f.getModifiers())) {
                        fields.add(f);
                    }
                }
            }
            fields.stream()
                .sorted(Comparator.comparingInt(it -> -it.getAnnotation(RegApp.class).priority()))
                .forEach(field -> {
                    field.setAccessible(true);
                    try {
                        AppRegistry.register((App) field.get(null));
                    } catch (IllegalAccessException e) {
                        e.printStackTrace();
                    }
                });
        }
    }
}
