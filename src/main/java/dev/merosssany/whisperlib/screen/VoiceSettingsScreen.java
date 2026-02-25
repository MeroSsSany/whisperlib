package dev.merosssany.whisperlib.screen;

import dev.merosssany.whisperlib.VoiceManager;
import dev.merosssany.whisperlib.data.Config;
import dev.merosssany.whisperlib.data.DataLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.widget.ForgeSlider;

public class VoiceSettingsScreen extends Screen {
    private final Screen lastScreen;
    
    public VoiceSettingsScreen(Screen lastScreen) {
        super(Component.literal("Whisper Voice Settings"));
        this.lastScreen = lastScreen;
    }
    
    @Override
    protected void init() {
        int centerX = this.width / 2;
        
        // 1. Volume Threshold Slider (0.000 to 0.100)
        this.addRenderableWidget(new ForgeSlider(centerX - 100, 60, 200, 20,
                Component.literal("Threshold: "), Component.empty(), 0.0, 0.1,
                VoiceManager.getVolumeThreshold(), 0.001, 3, true) {
            @Override
            protected void applyValue() {
                VoiceManager.setVolumeThreshold((float) this.getValue());
            }
        });
        
        // 2. Silence Timeout Slider (200ms to 2000ms)
        this.addRenderableWidget(new ForgeSlider(centerX - 100, 90, 200, 20,
                Component.literal("Silence Timeout: "), Component.literal("ms"), 200.0, 2000.0,
                VoiceManager.getSilenceTimeout(), 50.0, 0, true) {
            @Override
            protected void applyValue() {
                VoiceManager.setSilenceTimeout((int) this.getValue());
            }
        });
        
        this.addRenderableWidget(Button.builder(
                        Component.literal("Transcript: " + (Config.SHOW_TRANSCRIPT.get() ? "ON" : "OFF")),
                        b -> {
                            // Toggle the value
                            boolean newValue = !Config.SHOW_TRANSCRIPT.get();
                            Config.SHOW_TRANSCRIPT.set(newValue);
                            DataLoader.save(); // Ensure it writes to the .toml file
                            
                            // Update the button text immediately
                            b.setMessage(Component.literal("Transcript: " + (newValue ? "ON" : "OFF")));
                        })
                .bounds(centerX - 50, this.height - 80, 100, 20)
                .build());
        
        // 3. Back Button
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, (button) -> {
            this.minecraft.setScreen(this.lastScreen);
        }).bounds(centerX - 100, this.height - 40, 200, 20).build());
    }
    
    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 20, 0xFFFFFF);
        
        // --- DRAW LIVE VOLUME BAR ---
        int barWidth = 200;
        int barHeight = 10;
        int x = this.width / 2 - 100;
        int y = 130;
        
        float currentVol = VoiceManager.getLastRms(); // We need to add this to VoiceManager
        float threshold = VoiceManager.getVolumeThreshold();
        
        // Background bar (Gray)
        guiGraphics.fill(x, y, x + barWidth, y + barHeight, 0xFF444444);
        
        // Progress bar (Green if above threshold, Yellow if below)
        int scaledVol = (int) (Math.min(currentVol / 0.1f, 1.0f) * barWidth);
        int color = currentVol > threshold ? 0xFF55FF55 : 0xFFFFFF55;
        guiGraphics.fill(x, y, x + scaledVol, y + barHeight, color);
        
        // Threshold marker (Red line)
        int markerX = x + (int) ((threshold / 0.1f) * barWidth);
        guiGraphics.fill(markerX, y - 2, markerX + 1, y + barHeight + 2, 0xFFFF5555);
        
        guiGraphics.drawString(this.font, "Live Mic Level", x, y - 12, 0xAAAAAA);
        
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }
}