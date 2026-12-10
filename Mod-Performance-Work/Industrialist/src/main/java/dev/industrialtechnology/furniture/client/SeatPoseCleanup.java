package dev.industrialtechnology.furniture.client;

import cpw.mods.fml.common.eventhandler.*;
import dev.industrialtechnology.furniture.EntitySeat;
import net.minecraftforge.client.event.RenderPlayerEvent;

/** RenderPlayer reuses these models for every player and the first-person hand. */
public final class SeatPoseCleanup {
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void afterPlayer(RenderPlayerEvent.Post event){
        if(!(event.entityPlayer.ridingEntity instanceof EntitySeat))return;
        event.renderer.modelBipedMain.isRiding=false;
        event.renderer.modelArmor.isRiding=false;
        event.renderer.modelArmorChestplate.isRiding=false;
    }
}
