package dev.merosssany.whisperlib;

import com.mojang.logging.LogUtils;
import dev.merosssany.whisperlib.data.Config;
import dev.merosssany.whisperlib.data.DataLoader;
import io.github.givimad.whisperjni.WhisperJNI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoader;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.ModLoadingStage;
import net.minecraftforge.fml.ModLoadingWarning;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import dev.merosssany.whisperlib.screen.ConfigScreen;

import java.io.IOException;

@Mod(WhisperLib.MODID)
public class WhisperLib {
    public static final String MODID = "whisperlib";
    private static final Logger LOGGER = LogUtils.getLogger();
    
    public WhisperLib() {
        try {
            WhisperJNI.loadLibrary();
        } catch (IOException e) {
            ModLoader.get().addWarning(new ModLoadingWarning(ModLoadingContext.get().getActiveContainer().getModInfo(),
                    ModLoadingStage.CONSTRUCT, "\"Whisper AI\" is not loaded; whisperlib will not function properly.", e
            ));
        }
        
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Config.SPEC, "whisperlib-client.toml");
        
        ModLoadingContext.get().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, lastScreen) -> new ConfigScreen(lastScreen))
        );
        
        MinecraftForge.EVENT_BUS.addListener(this::onShutDown);
        
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        
        // 2. Register the setup method
        modEventBus.addListener(this::setup);
    }
    
    public static void showToast(String title, String message) {
        Minecraft.getInstance().getToasts().addToast(new SystemToast(
                SystemToast.SystemToastIds.PERIODIC_NOTIFICATION,
                Component.literal(title),
                Component.literal(message)
        ));
    }
    
    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(DataLoader::loadFromConfig);
    }
    
    private void onShutDown(GameShuttingDownEvent event) {
        VoiceManager.terminate();
    }
}
