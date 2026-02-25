package dev.merosssany.whisperlib.data;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public class Config {
    public static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec SPEC;
    
    // These will hold our actual values
    public static final ForgeConfigSpec.ConfigValue<String> SELECTED_MODEL;
    public static final ForgeConfigSpec.IntValue REFRESH_TIME;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DOWNLOADED_MODELS;
    public static final ForgeConfigSpec.BooleanValue SHOW_TRANSCRIPT;
    public static final ForgeConfigSpec.DoubleValue THRESHOLD;
    public static final ForgeConfigSpec.IntValue TIMEOUT;
    
    static {
        BUILDER.push("Whisper AI Model Settings");
        
        SELECTED_MODEL = BUILDER
                .comment("The model currently selected for voice recognition.")
                .define("selectedModel", "none");
        
        DOWNLOADED_MODELS = BUILDER
                .comment("List of models currently downloaded in the config folder.")
                .defineList("downloadedModels",
                        List.of(), // Default value (if empty)
                        entry -> entry instanceof String); // Validator
        
        REFRESH_TIME = BUILDER
                .comment("Time for the manifest to be redownloaded.")
                .defineInRange("days", 36, 0, 356)
        ;
        
        BUILDER.pop();
        BUILDER.push("WhisperLib Settings");
        
        SHOW_TRANSCRIPT = BUILDER
                .comment("Should the transcribed voice text be displayed?")
                .define("show_transcript", true);
        
        TIMEOUT = BUILDER
                .comment("The silence timeout.\nWhen to send message to AI after silence.")
                .defineInRange("timeout", 800, 0,3000);
        
        THRESHOLD = BUILDER
                .comment("At what threshold should WhisperLib detect speech.")
                .defineInRange("threshold", 0.02, 0.001, 1)
                ;
        
        BUILDER.pop();
        SPEC = BUILDER.build();
    }
}
