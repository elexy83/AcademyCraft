package cn.academy.item;

import cn.academy.ACBlocks;
import cn.academy.Resources;
import cn.academy.event.MatterUnitHarvestEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.util.PlayerUtils;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The matter unit class. Have a simple material system for registration.
 * @author WeAthFolD
 * <p>
 * 1.21: the material is the 1.12 metadata ({@link ItemMeta}); the "frame" model predicate is registered client side
 * (ItemModelPredicates).
 */
public class ItemMatterUnit extends Item implements ISubItems {

    public static class MatterMaterial {

        public final String name;
        public final Identifier texture;
        public final Block block;
        private int id;

        public MatterMaterial(String _name, Block block) {
            this(_name, block, Resources.getTexture("items/matter_unit/" + _name + "_mat"));
        }

        public MatterMaterial(String _name, Block _block, Identifier tex) {
            name = _name;
            texture = tex;
            block = _block;
        }

    }

    private static List<MatterMaterial> materials = new ArrayList<>();

    public static final MatterMaterial MAT_NONE = new MatterMaterial("none", Blocks.AIR);
    public static final MatterMaterial MAT_PHASE_LIQUID = new MatterMaterial("phase_liquid", ACBlocks.imag_phase);

    static {
        // !!! Order is important here, only append at the end
        addMatterMaterial(MAT_NONE);
        addMatterMaterial(MAT_PHASE_LIQUID);
    }

    private static void addMatterMaterial(MatterMaterial mat) {
        for(MatterMaterial prev : materials) {
            if(prev.name.equals(mat.name))
                throw new RuntimeException("Duplicate MatterMaterial Key " + mat.name);
        }
        mat.id = materials.size();
        materials.add(mat);
    }

    public static MatterMaterial getMatterMaterial(String name) {
        for(MatterMaterial mat : materials) {
            if(mat.name.equals(name))
                return mat;
        }
        return null;
    }

    //------


    public ItemMatterUnit() {
        // setMaxStackSize(16); hasSubtypes = true
        super(new Item.Settings().maxCount(16));
    }

    /** The "frame" item property of the original (client: ItemModelPredicates). */
    public static float getFrame() {
        return (int) (cn.lambdalib2.util.GameTimer.getTime() * 4) % 4;
    }

    public MatterMaterial getMaterial(ItemStack stack) {
        if(stack.getItem() != this || ItemMeta.get(stack) >= materials.size())
            return null;
        MatterMaterial mat = materials.get(ItemMeta.get(stack));
        if(mat == null) {
            setMaterial(stack, MAT_NONE);
            return MAT_NONE;
        }
        return mat;
    }

    public void setMaterial(ItemStack stack, MatterMaterial mat) {
        ItemMeta.set(stack, mat.id);
    }

    public void setMaterial(ItemStack stack, String name) {
        setMaterial(stack, getMatterMaterial(name));
    }

    public ItemStack create(String name) {
        return create(getMatterMaterial(name));
    }

    public ItemStack create(MatterMaterial mat) {
        ItemStack ret = new ItemStack(this);
        setMaterial(ret, mat);
        return ret;
    }

    /**
     * Item#rayTrace(world, player, useLiquids) of 1.12: Forge's REACH_DISTANCE (5); with liquids the ray stops on
     * liquid sources, without them the blocks without collision box are ignored.
     */
    private static BlockHitResult rayTrace(World worldIn, PlayerEntity playerIn, boolean useLiquids) {
        float f = playerIn.getPitch();
        float f1 = playerIn.getYaw();
        Vec3d vec3d = playerIn.getEyePos();
        float f2 = MathHelper.cos(-f1 * 0.017453292F - (float)Math.PI);
        float f3 = MathHelper.sin(-f1 * 0.017453292F - (float)Math.PI);
        float f4 = -MathHelper.cos(-f * 0.017453292F);
        float f5 = MathHelper.sin(-f * 0.017453292F);
        float f6 = f3 * f4;
        float f7 = f2 * f4;
        double d3 = 5.0;
        Vec3d vec3d1 = vec3d.add((double)f6 * d3, (double)f5 * d3, (double)f7 * d3);
        return worldIn.raycast(new RaycastContext(vec3d, vec3d1,
                useLiquids ? RaycastContext.ShapeType.OUTLINE : RaycastContext.ShapeType.COLLIDER,
                useLiquids ? RaycastContext.FluidHandling.SOURCE_ONLY : RaycastContext.FluidHandling.NONE,
                playerIn));
    }

    /** onItemRightClick of 1.12 (its SUCCESS didn't swing the hand: CONSUME). */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        boolean isNone = getMaterial(stack) == MAT_NONE;
        BlockHitResult rayRes = rayTrace(world, player, isNone);

        if (rayRes == null || rayRes.getType() == HitResult.Type.MISS) {
            return TypedActionResult.pass(stack);
        } else {
            if (rayRes.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = rayRes.getBlockPos();

                if (!world.canPlayerModifyAt(player, pos)) {
                    return TypedActionResult.pass(stack);
                }

                if (isNone) {
                    if (!player.canPlaceOn(pos, rayRes.getSide(), stack)) {
                        return TypedActionResult.pass(stack);
                    }

                    Block b = world.getBlockState(pos).getBlock();
                    for(MatterMaterial m : materials) {
                        if(m.block == b) {
                            // Match, merge the stack.
                            ItemStack newStack = new ItemStack(this);
                            this.setMaterial(newStack, m);
                            int left = PlayerUtils.mergeStackable(player.getInventory(), newStack);
                            if(left > 0 && !world.isClient) {
                                newStack.setCount(left);
                                player.dropItem(newStack, false);
                            }
                            // --stackSize
                            if(!player.getAbilities().creativeMode) {
                                stack.decrement(1);
                            }
                            // Clear block
                            world.setBlockState(pos, Blocks.AIR.getDefaultState());
                            MinecraftForge.EVENT_BUS.post(new MatterUnitHarvestEvent(player, m));
                            break;
                        }
                    }
                } else {
                    if (!player.canPlaceOn(pos, rayRes.getSide(), stack)) {
                        return TypedActionResult.pass(stack);
                    }
                    if(world.getBlockState(pos).isReplaceable()) {
                        world.setBlockState(pos, getMaterial(stack).block.getDefaultState());
                    } else {
                        BlockPos npos = pos.offset(rayRes.getSide());
                        world.setBlockState(npos, getMaterial(stack).block.getDefaultState());
                    }
                    ItemStack newStack = new ItemStack(this);
                    this.setMaterial(newStack, MAT_NONE);
                    int left = PlayerUtils.mergeStackable(player.getInventory(), newStack);
                    if(left > 0 && !world.isClient) {
                        newStack.setCount(left);
                        player.dropItem(newStack, true);
                    }
                    if(!player.getAbilities().creativeMode) {
                        stack.decrement(1);
                    }
                    MinecraftForge.EVENT_BUS.post(new MatterUnitHarvestEvent(player, MAT_NONE));
                }
            }

            return TypedActionResult.consume(stack);
        }
    }

    @Override
    public String getTranslationKey(ItemStack stack) {
        return getTranslationKey() + "_" + getMaterial(stack).name;
    }

    @Override
    public void getSubItems(Consumer<ItemStack> items) {
        for(MatterMaterial mat : materials) {
            ItemStack stack = new ItemStack(this);
            setMaterial(stack, mat);
            items.accept(stack);
        }
    }

}
