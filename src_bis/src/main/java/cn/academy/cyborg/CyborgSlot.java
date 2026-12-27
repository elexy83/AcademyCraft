package cn.academy.cyborg;

import net.minecraft.text.Text;

import java.util.Locale;

/** Where a cyborg part goes on a body (not part of the original mod): one part each. */
public enum CyborgSlot {

    BRAIN, RIGHT_EYE, LEFT_EYE, HEART, TORSO, SKIN, BACK, RIGHT_ARM, LEFT_ARM, LEGS;

    public final String id = name().toLowerCase(Locale.ROOT);

    private static final CyborgSlot[] ALL = values();

    public Text getName() {
        return Text.translatable("ac.cyborg.slot." + id);
    }

    /** The slot of that number, the first one if there is none. */
    public static CyborgSlot of(int ordinal) {
        return ALL[ordinal >= 0 && ordinal < ALL.length ? ordinal : 0];
    }

}
