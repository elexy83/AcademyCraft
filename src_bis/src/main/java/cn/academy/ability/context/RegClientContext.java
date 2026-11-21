package cn.academy.ability.context;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Constructor;

/**
 * Mark this on a {@link ClientContext} class. That context class will work as a companion class that is only
 * constructed at local/client, but will receive all the context messages all the same. You can use this feature to
 * reduce side dependency issue and make code more clear.
 * <p>
 * Port: without classpath scanning, the annotated classes are passed to {@link Impl#register(Class[])} from the client
 * initializer.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RegClientContext {
    Class<? extends Context> value();

    final class Impl {
        private Impl() {}

        @SafeVarargs
        public static void register(Class<? extends ClientContext>... types) {
            for (Class<? extends ClientContext> type : types) {
                RegClientContext anno = type.getAnnotation(RegClientContext.class);
                if (anno == null) {
                    throw new IllegalArgumentException(type + " isn't annotated with @RegClientContext");
                }
                boolean found = false;
                for (Constructor<?> ctor : type.getDeclaredConstructors()) {
                    if (ctor.getParameterCount() == 1 &&
                            Context.class.isAssignableFrom(ctor.getParameterTypes()[0])) {
                        ctor.setAccessible(true);
                        ClientContext.clientTypes.put(anno.value(), ctx -> {
                            try {
                                return (ClientContext) ctor.newInstance(ctx);
                            } catch (Exception ex) {
                                throw new RuntimeException(ex);
                            }
                        });
                        found = true;
                        break;
                    }
                }

                if (!found) {
                    throw new IllegalArgumentException("No appropriate constructor found for " + type);
                }
            }
        }
    }
}
