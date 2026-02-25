package dev.merosssany.whisperlib.events;

import net.minecraftforge.eventbus.api.Event;

public class WhisperVoiceResult extends Event {
    private final String text;
    
    public WhisperVoiceResult(String text) {
        this.text = text;
    }
    
    public String getText() {
        return text;
    }
}
