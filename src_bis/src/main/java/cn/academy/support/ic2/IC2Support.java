package cn.academy.support.ic2;

import cn.academy.ACBlocks;
import cn.academy.AcademyCraft;
import cn.academy.support.EnergyBlockHelper;
import cn.academy.support.EnergyItemHelper;
import cn.academy.support.EnergyItemHelper.EnergyItemManager;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.ComponentChanges;
import net.minecraft.component.ComponentType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;

import java.util.Map;
import java.util.Optional;

/**
 * Port of IC2Support on Team Reborn Energy, the energy API of Fabric's tech mods: its unit (E) is roughly IC2's EU,
 * so the bridges keep the original's rate (1 IF = 1 E). Like the original with IC2, everything exists only when the
 * API is loaded (team_reborn_energy, bundled by the mods that use it).
 * <p>
 * Chosen by the user for the port: the EU pair only (RF and EU being the same unit on Fabric, both pairs would make an
 * energy loop), crafted with the recipes of the original's RF pair (the IC2 recipes needed IC2's copper cable and
 * BatBox). IC2SkillHelper (arcs around IC2 cables when an ability is activated) has no equivalent: Team Reborn's API has
 * no cables.
 *
 * @author KSkun
 */
public class IC2Support {

    /** Team Reborn Energy's mod id (IC2's in the original). */
    public static final String TR_ENERGY_MODID = "team_reborn_energy";

    /**
     * The convert rate from EU (Team Reborn's E) to IF (1IF = <CONV_RATE>EU).
     */
    public static final double CONV_RATE = 1;

    public static BlockEUInput euInput;
    public static BlockEUOutput euOutput;
    public static BlockItem item_euInput;
    public static BlockItem item_euOutput;

    public static BlockEntityType<TileEUInput> TILE_EU_INPUT;
    public static BlockEntityType<TileEUOutput> TILE_EU_OUTPUT;

    public static boolean isLoaded() {
        return FabricLoader.getInstance().isModLoaded(TR_ENERGY_MODID);
    }

    public static double eu2if(double euEnergy) {
        return euEnergy / CONV_RATE;
    }

    public static double if2eu(double ifEnergy) {
        return ifEnergy * CONV_RATE;
    }

    /** registerBlocks / registerItems of the original (+ @RegTileEntity of the tiles). */
    public static void register() {
        euInput = new BlockEUInput();
        euOutput = new BlockEUOutput();
        item_euInput = new BlockItem(euInput, new Item.Settings());
        item_euOutput = new BlockItem(euOutput, new Item.Settings());
        ACBlocks.registerExtra("eu_input", euInput, item_euInput);
        ACBlocks.registerExtra("eu_output", euOutput, item_euOutput);

        TILE_EU_INPUT = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("tileeuinput"),
            BlockEntityType.Builder.create(TileEUInput::new, euInput).build(null));
        TILE_EU_OUTPUT = Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("tileeuoutput"),
            BlockEntityType.Builder.create(TileEUOutput::new, euOutput).build(null));
    }

    /** init (FMLInitializationEvent) of the original. The recipes are data (load condition: team_reborn_energy). */
    public static void init() {
        EnergyStorage.SIDED.registerForBlockEntity((tile, dir) -> tile.energyStorage, TILE_EU_INPUT);
        EnergyStorage.SIDED.registerForBlockEntity((tile, dir) -> tile.energyStorage, TILE_EU_OUTPUT);

        EnergyBlockHelper.register(new EUSinkManager());
        EnergyBlockHelper.register(new EUSourceManager());
        EnergyItemHelper.register(new IC2EnergyItemManager());
        AcademyCraft.log.info("Team Reborn Energy support has been loaded.");
    }

}

/**
 * IC2EnergyItemManager of the original: the items with Team Reborn energy (IC2's IElectricItem). IC2's transfer
 * limit (ignoreTransferLimit) has no equivalent: the items' own insertion / extraction limits apply.
 */
class IC2EnergyItemManager implements EnergyItemManager {

    @Override
    public boolean isSupported(ItemStack stack) {
        return !stack.isEmpty() && EnergyStorageUtil.isEnergyStorage(stack);
    }

    @Override
    public double getEnergy(ItemStack stack) {
        EnergyStorage storage = storage(stack);
        return storage == null ? 0 : storage.getAmount();
    }

    @Override
    public void setEnergy(ItemStack stack, double energy) {
        double current = getEnergy(stack);
        double delta = energy - current;
        if (delta > 0) {
            charge(stack, delta, true);
        } else {
            pull(stack, -delta, true);
        }
    }

    @Override
    public double charge(ItemStack stack, double amt, boolean ignoreBandwidth) {
        EnergyStorage storage = storage(stack);
        if (storage == null) {
            return amt;
        }
        long transferred;
        try (Transaction transaction = Transaction.openOuter()) {
            transferred = storage.insert((long) amt, transaction);
            transaction.commit();
        }
        return amt - transferred;
    }

    @Override
    public double pull(ItemStack stack, double amt, boolean ignoreBandwidth) {
        EnergyStorage storage = storage(stack);
        if (storage == null) {
            return 0;
        }
        long pulled;
        try (Transaction transaction = Transaction.openOuter()) {
            pulled = storage.extract((long) amt, transaction);
            transaction.commit();
        }
        return pulled;
    }

    /**
     * The item's energy storage, with the stack itself as its slot: IC2's ElectricItem manager changed the stack in
     * place, Team Reborn's storages give back a new stack (same item, other components) whose data is copied into it.
     */
    private static EnergyStorage storage(ItemStack stack) {
        SingleStackStorage slot = new SingleStackStorage() {
            @Override
            protected ItemStack getStack() {
                return stack;
            }

            @Override
            protected void setStack(ItemStack newStack) {
                copyInto(newStack, stack);
            }
        };
        return EnergyStorage.ITEM.find(stack, ContainerItemContext.ofSingleSlot(slot));
    }

    /** Makes {@code into} (same item) equal to {@code from}: count and components. */
    private static void copyInto(ItemStack from, ItemStack into) {
        ComponentChanges target = from.getComponentChanges();
        for (Map.Entry<ComponentType<?>, Optional<?>> entry : into.getComponentChanges().entrySet()) {
            if (target.get(entry.getKey()) == null) {
                // Back to the item's default value
                Object def = into.getItem().getComponents().get(entry.getKey());
                if (def != null) {
                    setUnchecked(into, entry.getKey(), def);
                } else {
                    into.remove(entry.getKey());
                }
            }
        }
        into.applyChanges(target);
        into.setCount(from.getCount());
    }

    @SuppressWarnings("unchecked")
    private static <T> void setUnchecked(ItemStack stack, ComponentType<T> type, Object value) {
        stack.set(type, (T) value);
    }

}
