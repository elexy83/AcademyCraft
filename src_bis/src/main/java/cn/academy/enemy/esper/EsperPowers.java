package cn.academy.enemy.esper;

import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The powers of the rogue espers. Each new esper draws one at random. The index of a power is synced to the clients, its
 * id is saved.
 */
public final class EsperPowers {

    private EsperPowers() {}

    private static final List<EsperPower> POWERS = new ArrayList<>();

    public static final PyrokinesisPower PYROKINESIS = add(new PyrokinesisPower());
    public static final TelekinesisPower TELEKINESIS = add(new TelekinesisPower());

    private static <P extends EsperPower> P add(P p) {
        POWERS.add(p);
        return p;
    }

    public static List<EsperPower> all() {
        return Collections.unmodifiableList(POWERS);
    }

    public static EsperPower byIndex(int i) {
        return i >= 0 && i < POWERS.size() ? POWERS.get(i) : PYROKINESIS;
    }

    public static int indexOf(EsperPower p) {
        return Math.max(0, POWERS.indexOf(p));
    }

    @Nullable
    public static EsperPower byId(String id) {
        for (EsperPower p : POWERS) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    /** The power of a new esper. */
    public static EsperPower random(Random r) {
        return POWERS.get(r.nextInt(POWERS.size()));
    }

}
