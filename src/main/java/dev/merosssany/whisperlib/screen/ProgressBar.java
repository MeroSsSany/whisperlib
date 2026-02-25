package dev.merosssany.whisperlib.screen;

import dev.merosssany.whisperlib.data.DataLoader;
import net.minecraft.client.gui.GuiGraphics;

public class ProgressBar {
    private final int x, y, width, height;
    private float currentLerpWidth = 0;
    
    public ProgressBar(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }
    
    public void draw(GuiGraphics graphics) {
        long total = DataLoader.totalSize.get();
        long current = DataLoader.downloadedBytes.get();
        
        if (total <= 0) return;
        
        currentLerpWidth = (float) width * ((float) current / total);
        
        // 1. Background
        graphics.fill(x, y, x + width, y + height, 0xFF333333);
        
        // 2. Progress (Added FF for 100% Opacity)
        graphics.fill(x, y, x + (int)currentLerpWidth, y + height, 0xFF0915BD);
        
        // 3. Border
        graphics.renderOutline(x, y, width, height, 0xFFAAAAAA);
    }
}