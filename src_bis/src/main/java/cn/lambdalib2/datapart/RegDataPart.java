package cn.lambdalib2.datapart;

import cn.lambdalib2.util.Side;
import net.minecraft.entity.Entity;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Arrays;
import java.util.EnumSet;

/**
 * Port of LambdaLib2 RegDataPart. Without classpath scanning, annotated classes are passed to
 * {@link #register(Class[])} explicitly (then {@link EntityData#bake()} is called once).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RegDataPart {

    /**
     * @return The type that this DataPart applies on. Also applies for all subclasses.
     */
    Class<? extends Entity> value();

    /**
     * @return At what sides this DataPart should be constructed
     */
    Side[] side() default { Side.CLIENT, Side.SERVER };

    final class Impl {
        private Impl() {}

        /**
         * Registers the given DataPart classes, reading their {@link RegDataPart} annotation.
         */
        @SuppressWarnings("unchecked")
        public static void register(Class<? extends DataPart<?>>... types) {
            for (Class<? extends DataPart<?>> type : types) {
                RegDataPart anno = type.getAnnotation(RegDataPart.class);
                if (anno == null) {
                    throw new IllegalArgumentException(type + " is not annotated with @RegDataPart");
                }
                Class<? extends Entity> regType = anno.value();
                EntityData.register(
                        (Class) type,
                        EnumSet.copyOf(Arrays.asList(anno.side())),
                        regType::isAssignableFrom
                );
            }
        }
    }
}
