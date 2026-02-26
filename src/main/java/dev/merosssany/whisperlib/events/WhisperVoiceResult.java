package dev.merosssany.whisperlib.events;

import net.minecraftforge.eventbus.api.Event;

import java.util.regex.Pattern;

public class WhisperVoiceResult extends Event {
    private final String text;
    private static final Pattern NOISE_FILTER = Pattern.compile("[\\[\\(].*?[\\]\\)]");
    
    public WhisperVoiceResult(String text) {
        this.text = text;
    }
    
    public String getText() {
        return text;
    }
    
    public String getSpokenText() {
        if (text == null) return "";
        
        // 1. Remove tags like [MUSIC] or (laughter)
        String filtered = NOISE_FILTER.matcher(text).replaceAll("");
        
        // 2. Clean up extra spaces left behind and trim
        return filtered.replaceAll("\\s+", " ").trim();
    }
}
