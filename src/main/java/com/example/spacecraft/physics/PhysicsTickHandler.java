package com.example.spacecraft.physics;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.example.spacecraft.SpaceCraftMod;

@Mod.EventBusSubscriber(modid = SpaceCraftMod.MOD_ID)
public final class PhysicsTickHandler {
    private PhysicsTickHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && RapierNative.isLoaded()) {
            RapierNative.step();
        }
    }
}
