package cn.academy.assembly;

import cn.academy.AcademyCraft;
import cn.academy.item.ISubItems;
import net.minecraft.component.ComponentType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The plan of an object (not part of the original mod, see ASSEMBLY_UNIT.md): right click, and its reader can make this object
 * with the Precision Assembly Unit, forever. Which one is in the component academy:plan; the blueprint that Baba Yoshio carries
 * (an item of its own) is always the one of his Great Dane.
 */
public class ItemPlan extends Item implements ISubItems {

    /** The id of the item that a plan is the plan of. */
    public static final ComponentType<Identifier> OBJECT = ComponentType.<Identifier>builder().codec(Identifier.CODEC)
            .packetCodec(Identifier.PACKET_CODEC).build();

    /** Whether the player who looks at it knows that plan (set by the client). */
    public static Predicate<Identifier> known = id -> false;

    @Nullable
    private final Identifier always;

    /** @param always what it is always the plan of (null: what its component says) */
    public ItemPlan(@Nullable String always) {
        super(new Item.Settings().rarity(Rarity.UNCOMMON));
        this.always = always == null ? null : AcademyCraft.id(always);
    }

    /** The plan of an item. */
    public static ItemStack of(Identifier object) {
        ItemPlan own = AssemblyContent.DANE_PLAN;
        if (object.equals(own.always)) {
            return new ItemStack(own);
        }
        ItemStack s = new ItemStack(AssemblyContent.PLAN);
        s.set(OBJECT, object);
        return s;
    }

    /** What it is the plan of (null: it isn't a plan, or it is blank). */
    @Nullable
    public static Identifier object(ItemStack stack) {
        return !(stack.getItem() instanceof ItemPlan p) ? null : p.always != null ? p.always : stack.get(OBJECT);
    }

    @Nullable
    private static Text name(ItemStack stack) {
        Identifier id = object(stack);
        return id == null ? null : Registries.ITEM.getOrEmpty(id).map(Item::getName).orElse(null);
    }

    @Override
    public Text getName(ItemStack stack) {
        Text of = always == null ? name(stack) : null;
        return of == null ? super.getName(stack) : Text.translatable("item.ac_assembly_plan.of", of);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        Identifier id = object(stack);
        Text name = name(stack);
        if (id == null || name == null) {
            return TypedActionResult.pass(stack);
        }
        if (!(user instanceof ServerPlayerEntity p)) {
            return known.test(id) ? TypedActionResult.fail(stack) : TypedActionResult.success(stack);
        }
        if (!AssemblyData.get(p).learn(List.of(id))) {
            p.sendMessage(Text.translatable("ac.assembly.already_known", name).formatted(Formatting.GRAY), true);
            return TypedActionResult.fail(stack);
        }
        p.sendMessage(Text.translatable("ac.assembly.learned", name.copy().formatted(Formatting.AQUA)), false);
        world.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 1, 1);
        world.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.5f, 1.8f);
        stack.decrementUnlessCreative(1, p);
        return TypedActionResult.success(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        super.appendTooltip(stack, context, tooltip, type);
        Identifier id = object(stack);
        if (id == null) {
            tooltip.add(Text.translatable("item.ac_assembly_plan.blank").formatted(Formatting.GRAY));
            return;
        }
        if (always != null) {
            tooltip.add(Text.translatable(getTranslationKey() + ".desc").formatted(Formatting.GRAY));
        }
        tooltip.add(Text.translatable("item.ac_assembly_plan.desc").formatted(Formatting.GRAY));
        tooltip.add(known.test(id) ? Text.translatable("item.ac_assembly_plan.known").formatted(Formatting.DARK_AQUA) :
                Text.translatable("item.ac_assembly_plan.learn").formatted(Formatting.YELLOW));
    }

    /** In the creative tab: one of each. */
    @Override
    public void getSubItems(Consumer<ItemStack> items) {
        if (always != null) {
            items.accept(new ItemStack(this));
            return;
        }
        for (Item i : AssemblyContent.planned()) {
            items.accept(of(AssemblyRecipe.object(i)));
        }
    }

}
