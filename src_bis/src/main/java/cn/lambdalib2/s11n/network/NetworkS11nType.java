package cn.lambdalib2.s11n.network;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Port of LambdaLib2 NetworkS11nType. In the port there is no classpath scanning: annotated types are
 * registered explicitly (see NetworkS11n#register), or lazily by name when first serialized.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface NetworkS11nType {
}
