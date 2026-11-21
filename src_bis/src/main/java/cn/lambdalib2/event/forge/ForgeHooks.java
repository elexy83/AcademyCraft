package cn.lambdalib2.event.forge;

import cn.lambdalib2.event.MinecraftForge;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Port of the Forge hooks that post the vanilla events used by LambdaLib2 / AcademyCraft.
 * Called from the LambdaLib2 mixins at the same code locations as the Forge patches.
 */
public final class ForgeHooks {

    private ForgeHooks() {}

    /** @return true if the entity update should be skipped (event canceled). */
    /**
     * Forge's Block#getHarvestLevel(state): the pickaxe tier needed (0 wood, 1 stone, 2 iron, 3 diamond), -1 when no
     * tool is needed. 1.21 keeps it in the "needs tool" block tags.
     */
    public static int getHarvestLevel(net.minecraft.block.BlockState state) {
        if (!state.isToolRequired())
            return -1;
        if (state.isIn(net.minecraft.registry.tag.BlockTags.NEEDS_DIAMOND_TOOL))
            return 3;
        if (state.isIn(net.minecraft.registry.tag.BlockTags.NEEDS_IRON_TOOL))
            return 2;
        if (state.isIn(net.minecraft.registry.tag.BlockTags.NEEDS_STONE_TOOL))
            return 1;
        return 0;
    }

    public static boolean onLivingUpdate(LivingEntity entity) {
        return MinecraftForge.EVENT_BUS.post(new LivingEvent.LivingUpdateEvent(entity));
    }

    /** @return false if the attack should be canceled. */
    public static boolean onLivingAttack(LivingEntity entity, DamageSource src, float amount) {
        return !MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(entity, src, amount));
    }

    /** @return the new damage amount (0 if canceled). */
    public static float onLivingHurt(LivingEntity entity, DamageSource src, float amount) {
        LivingHurtEvent event = new LivingHurtEvent(entity, src, amount);
        return (MinecraftForge.EVENT_BUS.post(event) ? 0 : event.getAmount());
    }

    /** @return true if the death should be canceled. */
    public static boolean onLivingDeath(LivingEntity entity, DamageSource src) {
        return MinecraftForge.EVENT_BUS.post(new LivingDeathEvent(entity, src));
    }

    public static void onPlayerPreTick(PlayerEntity player) {
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.START, player));
    }

    public static void onPlayerPostTick(PlayerEntity player) {
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
    }
}
