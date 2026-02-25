package dev.merosssany.whisperlib.events.manager;

import dev.merosssany.whisperlib.KeyInputHandler;
import dev.merosssany.whisperlib.WhisperLib;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WhisperLib.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {
    @SubscribeEvent
    public static void onKeyRegister(RegisterKeyMappingsEvent event) {
        KeyInputHandler.register();
        event.register(KeyInputHandler.toggleVoskKey);
    }
}
