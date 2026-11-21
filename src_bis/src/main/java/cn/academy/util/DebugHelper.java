package cn.academy.util;

import cn.academy.AcademyCraft;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.forge.LivingHurtEvent;
import cn.lambdalib2.event.EventPriority;
import cn.lambdalib2.event.SubscribeEvent;

/**
 * Utils to help us debug.
 * @author WeAthFolD
 */
public class DebugHelper {

    /** FMLInitializationEvent callback of the original. */
    public static void init() {
        if(AcademyCraft.DEBUG_MODE) {
            MinecraftForge.EVENT_BUS.register(new DebugHelper());
        }
    }
    
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingAttack(LivingHurtEvent event) {
        if(event.getSource().getSource() instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) event.getSource().getSource();
            player.sendMessage(Text.translatable(
                String.format("%s: %.1f | %.1f/%.1f", event.getEntity().getClass().getSimpleName(), event.getAmount(),
                    event.getEntityLiving().getHealth(), event.getEntityLiving().getMaxHealth())));
        }
    }
    
}