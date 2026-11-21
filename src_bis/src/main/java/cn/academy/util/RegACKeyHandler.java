package cn.academy.util;

import cn.lambdalib2.input.KeyHandler;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Registers a static KeyHandler field into {@link ACKeyManager}. (client only)
 * Port: the classes holding annotated fields are passed to {@link Impl#register(Class[])}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface RegACKeyHandler {
    String name();

    int keyID();

    String comment() default "";

    final class Impl {
        private Impl() {}

        public static void register(Class<?>... holders) {
            for (Class<?> holder : holders) {
                for (Field field : holder.getDeclaredFields()) {
                    RegACKeyHandler anno = field.getAnnotation(RegACKeyHandler.class);
                    if (anno == null || !Modifier.isStatic(field.getModifiers())) continue;
                    field.setAccessible(true);
                    try {
                        ACKeyManager.instance.addKeyHandler(anno.name(), anno.comment(), anno.keyID(), (KeyHandler) field.get(null));
                    } catch (IllegalAccessException e) {
                        throw new RuntimeException(e);
                    }
                }
            }
        }
    }
}
