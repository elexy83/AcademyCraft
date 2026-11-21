package cn.academy.event;

import cn.academy.tutorial.ACTutorial;
import net.minecraft.entity.player.PlayerEntity;
import cn.lambdalib2.event.forge.PlayerEvent;

/**
 * Fired at both client and server when player has activated a new tutorial.
 */
public class TutorialActivatedEvent extends PlayerEvent {

    public final ACTutorial tutorial;

    public TutorialActivatedEvent(PlayerEntity player, ACTutorial tutorial) {
        super(player);
        this.tutorial = tutorial;
    }

}