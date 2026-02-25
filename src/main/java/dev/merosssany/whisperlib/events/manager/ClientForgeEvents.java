package dev.merosssany.whisperlib.events.manager;

import dev.merosssany.whisperlib.Interval;
import dev.merosssany.whisperlib.KeyInputHandler;
import dev.merosssany.whisperlib.VoiceManager;
import dev.merosssany.whisperlib.WhisperLib;
import dev.merosssany.whisperlib.data.Config;
import dev.merosssany.whisperlib.events.WhisperVoiceResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WhisperLib.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientForgeEvents {
    public static String transcription = "";
    public static Interval timer = new Interval(5000, () -> transcription = "");
    
    @SubscribeEvent
    public static void onKeyInput(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) { // Only check once per tick
            while (KeyInputHandler.toggleVoskKey.consumeClick()) {
                LocalPlayer player = Minecraft.getInstance().player;
                if (player == null) return;
                
                if (!VoiceManager.isListening()) {
                    VoiceManager.startListening();
                    
                    Minecraft.getInstance().player.displayClientMessage(
                            Component.literal("Whisper is now listening..."), true
                    );
                } else {
                    VoiceManager.stopListening();
                    
                    Minecraft.getInstance().player.displayClientMessage(
                            Component.literal("Whisper has stopped listening."), true
                    );
                }
            }
        }
    }
    
    @SubscribeEvent
    public static void onResult(WhisperVoiceResult result) {
        transcription = result.getText();
        timer.reset();
    }
    
    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (!timer.isActive()) timer.start();
        timer.update();
        
        Minecraft mc = Minecraft.getInstance();
        
        // Only draw if we have a reason to
        if (!transcription.isEmpty() && Config.SHOW_TRANSCRIPT.get()) {
            GuiGraphics graphics = event.getGuiGraphics();
            
            // Draw the actual tooltip box
            graphics.renderTooltip(
                    mc.font,
                    Component.literal(transcription),
                    4,
                    mc.font.lineHeight + 8
            );
        }
    }
}
