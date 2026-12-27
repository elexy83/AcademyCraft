package cn.academy.cyborg;

import cn.academy.ACBlocks;
import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.cyborg.unit.BlockTherapyUnit;
import cn.academy.cyborg.unit.TileTherapyUnit;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.multiblock.ItemBlockMulti;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Rarity;
import net.minecraft.util.TypedActionResult;

import java.util.List;

/**
 * The cyborg parts and the machine that installs them (not part of the original mod, see CYBORG.md): the fragment that Kuroyoru
 * Umidori drops, thirteen parts, the Cyborg Therapy Unit.
 */
public final class CyborgContent {

    private CyborgContent() {}

    /** A piece of one of Kuroyoru's arms: what the machine and the arms are made from. */
    public static final Item CYBORG_ARM_FRAGMENT = new Item(new Item.Settings().rarity(Rarity.RARE).fireproof()) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
            super.appendTooltip(stack, context, tooltip, type);
            tooltip.add(Text.translatable("item.ac_cyborg_arm_fragment.desc").formatted(Formatting.GRAY));
        }
    };

    public static final BlockTherapyUnit THERAPY_UNIT = new BlockTherapyUnit();
    public static final ItemBlockMulti THERAPY_UNIT_ITEM = new ItemBlockMulti(THERAPY_UNIT) {
        @Override
        public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
            super.appendTooltip(stack, context, tooltip, type);
            for (int i = 1; i <= 3; ++i) {
                tooltip.add(Text.translatable("tile.ac_cyborg_therapy_unit.desc" + i).formatted(Formatting.GRAY));
            }
        }
    };
    public static final BlockEntityType<TileTherapyUnit> THERAPY_UNIT_TILE =
            BlockEntityType.Builder.create(TileTherapyUnit::new, THERAPY_UNIT).build(null);

    /** Called after the original blocks, items and tile entities are registered. */
    public static void register() {
        ACItems.registerExtra("cyborg_arm_fragment", CYBORG_ARM_FRAGMENT);
        for (CyborgPart part : CyborgPart.values()) {
            ACItems.registerExtra(part.id, new ItemCyborgPart(part));
        }
        ACBlocks.registerExtra("cyborg_therapy_unit", THERAPY_UNIT, THERAPY_UNIT_ITEM);
        Registry.register(Registries.BLOCK_ENTITY_TYPE, AcademyCraft.id("cyborg_therapy_unit"), THERAPY_UNIT_TILE);
    }

    public static void registerEvents() {
        MinecraftForge.EVENT_BUS.register(new CyborgEffects.Events());
        // while he is frozen, or operated on, his hands do nothing
        AttackEntityCallback.EVENT.register((p, w, hand, e, hit) -> idle(p));
        AttackBlockCallback.EVENT.register((p, w, hand, pos, side) -> idle(p));
        UseEntityCallback.EVENT.register((p, w, hand, e, hit) -> idle(p));
        UseBlockCallback.EVENT.register((p, w, hand, hit) -> idle(p));
        UseItemCallback.EVENT.register((p, w, hand) -> CyborgEffects.isStill(p) ? TypedActionResult.fail(p.getStackInHand(hand)) :
                TypedActionResult.pass(ItemStack.EMPTY));
    }

    private static ActionResult idle(PlayerEntity p) {
        return CyborgEffects.isStill(p) ? ActionResult.FAIL : ActionResult.PASS;
    }

}
