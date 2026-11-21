package cn.academy.item;

import cn.academy.ability.client.ui.DeveloperUI;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.PortableDevData;
import cn.lambdalib2.util.SideUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: the rendering (onModelBake / initClient of the original) is in ItemDeveloperClient.
 */
public class ItemDeveloper extends ItemEnergyBase {

    public static final DeveloperType type = DeveloperType.PORTABLE;

    public ItemDeveloper() {
        // bFull3D = true (no 1.21 equivalent, the item is drawn by its TEISR)
        super(type.getEnergy(), type.getBandwidth());
    }

    public void afterRegistry() {
        if (SideUtils.isClient())
            ItemDeveloperClient.initClient(this);
    }

    /** onItemRightClick of 1.12 (its SUCCESS didn't swing the hand: CONSUME). */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        if(player.getWorld().isClient) {
            displayGui(player);
        }

        return TypedActionResult.consume(player.getStackInHand(hand));
    }

    private void displayGui(PlayerEntity player) {
        DeveloperUI.display(PortableDevData.get(player));
    }

    @Override
    public double getMaxEnergy() {
        return type.getEnergy();
    }

    @Override
    public double getBandwidth() {
        return type.getBandwidth();
    }

}
