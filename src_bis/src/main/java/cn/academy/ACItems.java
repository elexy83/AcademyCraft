package cn.academy;

import cn.academy.item.*;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Item registry for AcademyCraft - Fabric 1.21.1 port.
 *
 * Port notes:
 * - All items are now registered via Registry.register.
 * - InductionFactor: was a meta-based multi-model item (damage 0-3 for 4 categories).
 *   In Fabric/modern MC, use separate items or ModelPredicateProvider.
 *   For now registered as four separate items; TODO decide final approach.
 * - MatrixCore: had meta variants (0,1,2); same TODO.
 * - coin.afterRegistry(), developer_portable.afterRegistry() etc. are now called
 *   directly at end of register().
 */
public class ACItems {

    // ---- Terminal apps ----
    public static final ItemApp APP_SKILL_TREE          = new ItemApp("skill_tree");
    public static final ItemApp APP_FREQ_TRANSMITTER    = new ItemApp("freq_transmitter");
    public static final ItemApp APP_MEDIA_PLAYER        = new ItemApp("media_player");

    // ---- Components (simple items) ----
    public static final Item BRAIN_COMPONENT            = new Item(new Item.Settings());
    public static final Item CALC_CHIP                  = new Item(new Item.Settings());
    public static final Item DATA_CHIP                  = new Item(new Item.Settings());
    public static final Item INFO_COMPONENT             = new Item(new Item.Settings());
    public static final Item RESONANCE_COMPONENT        = new Item(new Item.Settings());
    public static final Item ENERGY_CONVERT_COMPONENT   = new Item(new Item.Settings());

    // ---- Crafting materials ----
    public static final Item CRYSTAL_LOW                = new Item(new Item.Settings());
    public static final Item CRYSTAL_NORMAL             = new Item(new Item.Settings());
    public static final Item CRYSTAL_PURE               = new Item(new Item.Settings());
    public static final Item CONSTRAINT_INGOT           = new Item(new Item.Settings());
    public static final Item CONSTRAINT_PLATE           = new Item(new Item.Settings());
    public static final Item IMAG_SILICON_INGOT         = new Item(new Item.Settings());
    public static final Item IMAG_SILICON_PIECE         = new Item(new Item.Settings());
    public static final Item RESO_CRYSTAL               = new Item(new Item.Settings());
    public static final Item NEEDLE                     = new Item(new Item.Settings());
    public static final Item WAFER                      = new Item(new Item.Settings());
    public static final Item REINFORCED_IRON_PLATE      = new Item(new Item.Settings());

    // ---- Equipment / Functional ----
    public static final FrequencyTransmitterItem FREQUENCY_TRANSMITTER = new FrequencyTransmitterItem();
    public static final ItemCoin            COIN                = new ItemCoin();
    public static final ItemDeveloper       DEVELOPER_PORTABLE  = new ItemDeveloper();
    public static final ItemEnergyBase      ENERGY_UNIT         = new ItemEnergyBase(10000, 20);
    public static final ItemInductionFactor INDUCTION_FACTOR    = new ItemInductionFactor();
    public static final ItemMagHook         MAG_HOOK            = new ItemMagHook();
    public static final ItemMagneticCoil    MAGNETIC_COIL       = new ItemMagneticCoil();
    public static final ItemMatrixCore      MAT_CORE            = new ItemMatrixCore();
    public static final ItemMatterUnit      MATTER_UNIT         = new ItemMatterUnit();
    public static final MediaItem           MEDIA_ITEM          = new MediaItem();
    public static final ItemSilbarn         SILBARN             = new ItemSilbarn();
    public static final ItemTerminalInstaller TERMINAL_INSTALLER = new ItemTerminalInstaller();
    public static final ItemTutorial        TUTORIAL            = new ItemTutorial();
    public static final ItemWindgenFan      WINDGEN_FAN         = new ItemWindgenFan();

    // ---- Logo (creative tab icon) ----
    public static final Item LOGO = new Item(new Item.Settings());

    private ACItems() {}

    public static void register() {
        // Creative tab registration
        Registry.register(Registries.ITEM_GROUP, AcademyCraft.CREATIVE_TAB_KEY,
                FabricItemGroup.builder()
                        .icon(() -> new ItemStack(LOGO))
                        .displayName(Text.translatable("itemGroup.academy.academycraft"))
                        .build());

        // Apps
        reg("app_skill_tree",           APP_SKILL_TREE);
        reg("app_freq_transmitter",     APP_FREQ_TRANSMITTER);
        reg("app_media_player",         APP_MEDIA_PLAYER);

        // Components
        reg("brain_component",          BRAIN_COMPONENT);
        reg("calc_chip",                CALC_CHIP);
        reg("data_chip",                DATA_CHIP);
        reg("info_component",           INFO_COMPONENT);
        reg("resonance_component",      RESONANCE_COMPONENT);
        reg("energy_convert_component", ENERGY_CONVERT_COMPONENT);

        // Materials
        reg("crystal_low",              CRYSTAL_LOW);
        reg("crystal_normal",           CRYSTAL_NORMAL);
        reg("crystal_pure",             CRYSTAL_PURE);
        reg("constraint_ingot",         CONSTRAINT_INGOT);
        reg("constraint_plate",         CONSTRAINT_PLATE);
        reg("imag_silicon_ingot",       IMAG_SILICON_INGOT);
        reg("imag_silicon_piece",       IMAG_SILICON_PIECE);
        reg("reso_crystal",             RESO_CRYSTAL);
        reg("needle",                   NEEDLE);
        reg("wafer",                    WAFER);
        reg("reinforced_iron_plate",    REINFORCED_IRON_PLATE);

        // Equipment
        reg("coin",                     COIN);
        reg("developer_portable",       DEVELOPER_PORTABLE);
        reg("energy_unit",              ENERGY_UNIT);
        reg("induction_factor",         INDUCTION_FACTOR);
        reg("mag_hook",                 MAG_HOOK);
        reg("magnetic_coil",            MAGNETIC_COIL);
        reg("mat_core",                 MAT_CORE);
        reg("matter_unit",              MATTER_UNIT);
        reg("media_item",               MEDIA_ITEM);
        reg("silbarn",                  SILBARN);
        reg("terminal_installer",       TERMINAL_INSTALLER);
        reg("frequency_transmitter",    FREQUENCY_TRANSMITTER);
        reg("tutorial",                 TUTORIAL);
        reg("windgen_fan",              WINDGEN_FAN);
        reg("logo",                     LOGO);

        // Post-registration hooks
        COIN.afterRegistry();
        DEVELOPER_PORTABLE.afterRegistry();
        MAG_HOOK.afterRegistry();
        SILBARN.afterRegistry();

        // Add all items to creative tab
        ItemGroupEvents.modifyEntriesEvent(AcademyCraft.CREATIVE_TAB_KEY).register(entries -> {
            entries.add(APP_SKILL_TREE);
            entries.add(APP_FREQ_TRANSMITTER);
            entries.add(APP_MEDIA_PLAYER);
            entries.add(BRAIN_COMPONENT);
            entries.add(CALC_CHIP);
            entries.add(DATA_CHIP);
            entries.add(INFO_COMPONENT);
            entries.add(RESONANCE_COMPONENT);
            entries.add(ENERGY_CONVERT_COMPONENT);
            entries.add(CRYSTAL_LOW);
            entries.add(CRYSTAL_NORMAL);
            entries.add(CRYSTAL_PURE);
            entries.add(CONSTRAINT_INGOT);
            entries.add(CONSTRAINT_PLATE);
            entries.add(IMAG_SILICON_INGOT);
            entries.add(IMAG_SILICON_PIECE);
            entries.add(RESO_CRYSTAL);
            entries.add(NEEDLE);
            entries.add(WAFER);
            entries.add(REINFORCED_IRON_PLATE);
            entries.add(COIN);
            entries.add(DEVELOPER_PORTABLE);
            entries.add(ENERGY_UNIT);
            entries.add(INDUCTION_FACTOR);
            entries.add(MAG_HOOK);
            entries.add(MAGNETIC_COIL);
            entries.add(MAT_CORE);
            entries.add(MATTER_UNIT);
            entries.add(MEDIA_ITEM);
            entries.add(SILBARN);
            entries.add(TERMINAL_INSTALLER);
            entries.add(FREQUENCY_TRANSMITTER);
            entries.add(TUTORIAL);
            entries.add(WINDGEN_FAN);
        });
    }

    private static void reg(String name, Item item) {
        Registry.register(Registries.ITEM, AcademyCraft.id(name), item);
    }
}
