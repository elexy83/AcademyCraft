package cn.lambdalib2.util;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Port of the parts of LambdaLib2 ReflectionUtils that don't depend on Forge's ASM data table.
 */
public class ReflectionUtils {

    /**
     * Get all the methods for a class, including those that are private or protected in parent class.
     * All the methods are made accessible.
     */
    public static List<Method> getAccessibleMethods(Class cls) {
        List<Method> ret = new ArrayList<>();

        while (cls != null) {
            for (Method m : cls.getDeclaredMethods()) {
                // Java 8 allowed setAccessible on every method; since Java 9 the JDK's own classes (e.g.
                // Object#finalize) refuse it: those methods stay in the list but inaccessible.
                m.trySetAccessible();
                ret.add(m);
            }
            cls = cls.getSuperclass();
        }

        return ret;
    }

}
