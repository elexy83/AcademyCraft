package cn.lambdalib2.registry.mc.gui;

import net.minecraft.util.Identifier;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Port of LambdaLib2 RegGuiHandler. Without classpath scanning, the classes holding the annotated static fields are
 * given to {@link Impl#register(String, Class[])} (common init), and {@link Impl#registerScreens()} is called by the
 * client initializer.
 * <p>
 * Each handler gets a screen handler type id "&lt;modid&gt;:&lt;declaring class&gt;_&lt;field&gt;" (the original used a hash of
 * the same "class#field" string as gui id).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface RegGuiHandler {

    final class Impl {
        private Impl() {}

        private static final List<GuiHandlerBase> handlers = new ArrayList<>();

        public static void register(String modid, Class<?>... classes) {
            for (Class<?> clz : classes) {
                for (Field field : clz.getDeclaredFields()) {
                    if (!field.isAnnotationPresent(RegGuiHandler.class))
                        continue;
                    if (!Modifier.isStatic(field.getModifiers()))
                        throw new IllegalArgumentException(field + " must be static");
                    try {
                        field.setAccessible(true);
                        GuiHandlerBase handler = (GuiHandlerBase) field.get(null);
                        String path = (field.getDeclaringClass().getSimpleName() + "_" + field.getName())
                                .toLowerCase(Locale.ROOT);
                        handler.init(Identifier.of(modid, path));
                        handlers.add(handler);
                    } catch (IllegalAccessException e) {
                        throw new RuntimeException(e);
                    }
                }
            }
        }

        /** Client initialization: the screens of the registered handlers. */
        public static void registerScreens() {
            for (GuiHandlerBase handler : handlers) {
                GuiHandlerBaseClient.registerScreens(handler);
            }
        }
    }
}
