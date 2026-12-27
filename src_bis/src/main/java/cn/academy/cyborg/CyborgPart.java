package cn.academy.cyborg;

import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The cyborg parts (not part of the original mod, see CYBORG.md), installed on a player by the Cyborg Therapy Unit. Most come
 * from the techniques of Academy City noted in terminologie_toaru.xlsx.
 */
public enum CyborgPart {

    /** An extra arm on the right shoulder blade: fires a Bomber Lance at whoever its wearer hits. */
    CYBORG_ARM(CyborgSlot.BACK),
    /** Fires a railgun without tossing the coin. */
    RAILGUN_ARM(CyborgSlot.RIGHT_ARM),
    /** The right hand works faster, bare as with an iron tool, and takes blocks out whole. */
    MICROMANIPULATOR(CyborgSlot.RIGHT_ARM),
    /** A long blade of nitrogen at a very high pressure, swung from the left hand (the Ultra-high Pressure Nitrogen Cutter of the
     *  anti-Accelerator weapon fires nitrogen; its id stays water_cutter). */
    WATER_CUTTER(CyborgSlot.LEFT_ARM),
    /** A long cleaver that unfolds from the left arm. */
    ULTRASONIC_BLADE(CyborgSlot.LEFT_ARM),
    /** Runs faster, jumps higher. */
    SPRINT_LEGS(CyborgSlot.LEGS),
    ARMORED_TORSO(CyborgSlot.TORSO),
    NIGHT_VISION_EYE(CyborgSlot.RIGHT_EYE, CyborgSlot.LEFT_EYE),
    /** Sees the living through the walls, for a while. */
    ECHO_FILTER_EYE(CyborgSlot.RIGHT_EYE, CyborgSlot.LEFT_EYE),
    /** Mental Out without its remote control. */
    QUICK_IRIS(CyborgSlot.RIGHT_EYE, CyborgSlot.LEFT_EYE),
    /** CP and overload recover faster. */
    BRAIN_COOLER(CyborgSlot.BRAIN),
    /** Instead of dying, he is frozen, then comes back to life. */
    CRYOGENIC_HEART(CyborgSlot.HEART),
    /** Still and crouching, he melts into the scenery. */
    CHAMELEON_SKIN(CyborgSlot.SKIN);

    public final String id = name().toLowerCase(Locale.ROOT);
    /** Where it can go. */
    public final List<CyborgSlot> slots;
    /** Its item (CyborgContent). */
    public ItemCyborgPart item;

    private static final CyborgPart[] ALL = values();

    CyborgPart(CyborgSlot... slots) {
        this.slots = List.copyOf(Arrays.asList(slots));
    }

    public boolean fits(CyborgSlot slot) {
        return slots.contains(slot);
    }

    public boolean isEye() {
        return slots.size() > 1;
    }

    @Nullable
    public static CyborgPart of(int ordinal) {
        return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null;
    }

    /** The part that this stack is, if it is one. */
    @Nullable
    public static CyborgPart of(ItemStack stack) {
        return stack.getItem() instanceof ItemCyborgPart i ? i.part : null;
    }

}
