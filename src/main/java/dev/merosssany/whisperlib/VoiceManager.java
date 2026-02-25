package dev.merosssany.whisperlib;

import com.mojang.logging.LogUtils;
import dev.merosssany.whisperlib.data.Config;
import dev.merosssany.whisperlib.data.DataLoader;
import dev.merosssany.whisperlib.events.WhisperVoiceResult;
import io.github.givimad.whisperjni.WhisperContext;
import io.github.givimad.whisperjni.WhisperFullParams;
import io.github.givimad.whisperjni.WhisperJNI;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import org.slf4j.Logger;

import javax.sound.sampled.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;

public class VoiceManager {
    private static WhisperJNI whisper;
    private static WhisperContext ctx;
    private static boolean isListening = false;
    
    private static final ArrayList<Float> audioAccumulator = new ArrayList<>();
    private static final Logger logger = LogUtils.getLogger();
    private static final Object LOCK = new Object();
    private static boolean isSpeaking;
    
    private static final LinkedBlockingQueue<float[]> processingQueue = new LinkedBlockingQueue<>();
    
    private static float VOLUME_THRESHOLD = 0.025f;
    private static int SILENCE_TIMEOUT_MS = 800;
    private static int silenceCounter = 0;
    private static float lastRms;
    
    public static void init() {
        Path path = DataLoader.getSelectedPath();
        if (path == null || !path.toFile().exists()) {
            logger.warn("WhisperLib: Cannot initialize! No model selected or file missing.");
            return;
        }
        
        try {
            whisper = new WhisperJNI();
            ctx = whisper.init(path.toAbsolutePath());
            logger.info("WhisperLib: Whisper initialized successfully!");
            
            // Start the background consumer thread
            startWorkerThread();
        } catch (Exception e) {
            logger.error("WhisperLib: Failed to initialize Whisper!", e);
        }
    }
    
    private static void startWorkerThread() {
        Thread worker = new Thread(() -> {
            while (true) { // Runs for the life of the app
                try {
                    // This blocks the thread until an item is added to the queue
                    float[] audioToProcess = processingQueue.take();
                    runInference(audioToProcess);
                    
                } catch (InterruptedException e) {
                    break;
                }
            }
        }, "Whisper-Inference-Worker");
        worker.setDaemon(true);
        worker.start();
    }
    
    private static void runInference(float[] buffer) {
        synchronized (LOCK) {
            if (ctx == null) return;
            WhisperFullParams params = new WhisperFullParams();
            params.language = "en";
            
            if (whisper.full(ctx, params, buffer, buffer.length) == 0) {
                int segments = whisper.fullNSegments(ctx);
                for (int i = 0; i < segments; i++) {
                    String text = whisper.fullGetSegmentText(ctx, i).trim();
                    if (!text.isEmpty()) {
                        logger.info("Whisper Result: {}", text);
                        // Send back to the main thread for Minecraft events
                        Minecraft.getInstance().execute(() ->
                                MinecraftForge.EVENT_BUS.post(new WhisperVoiceResult(text))
                        );
                    }
                }
            }
        }
    }
    
    public static void terminate() {
        synchronized (LOCK) {
            isListening = false;
            if (ctx != null) {
                ctx.close(); // Important for native memory!
                ctx = null;
            }
        }
    }
    
    public static void startListening() {
        if (isListening || ctx == null) return;
        isListening = true;
        WhisperLib.showToast("WhisperLib", "Started Listening...");
        
        AudioFormat format = new AudioFormat(16000, 16, 1, true, false);
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
        
        CompletableFuture.runAsync(() -> {
            try (TargetDataLine line = (TargetDataLine) AudioSystem.getLine(info)) {
                line.open(format);
                line.start();
                
                byte[] byteBuffer = new byte[3200]; // 100ms chunks
                
                while (isListening) {
                    int nBytes = line.read(byteBuffer, 0, byteBuffer.length);
                    if (nBytes <= 0) continue;
                    
                    float[] chunk = convertToFloat(byteBuffer, nBytes);
                    float rms = calculateRMS(chunk);
                    
                    lastRms = rms;
                    
                    synchronized (LOCK) {
                        if (rms > VOLUME_THRESHOLD) {
                            if (!isSpeaking) {
                                logger.info("WhisperLib: [Speech Started] (RMS: {})", String.format("%.4f", rms));
                                isSpeaking = true;
                            }
                            
                            // When we are above threshold, we ALWAYS reset silence
                            silenceCounter = 0;
                            for (float f : chunk) audioAccumulator.add(f);
                            
                        } else if (isSpeaking) {
                            // We are below threshold, but we were just speaking.
                            // We keep recording because this might be a small gap between words!
                            silenceCounter += 100; // Chunk is ~100ms
                            for (float f : chunk) audioAccumulator.add(f);
                            
                            if (silenceCounter >= SILENCE_TIMEOUT_MS) {
                                logger.info("WhisperLib: [Speech Stopped] Processing phrase...");
                                isSpeaking = false;
                                processBufferedAudio();
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.error("Whisper VAD Error: ", e);
            }
        });
    }
    
    private static void processBufferedAudio() {
        synchronized (LOCK) {
            if (audioAccumulator.isEmpty()) return;
            
            if (audioAccumulator.size() < 16000) {
                while (audioAccumulator.size() < 16000) audioAccumulator.add(0.0f);
            }
            
            float[] inferenceBuffer = new float[audioAccumulator.size()];
            for (int i = 0; i < audioAccumulator.size(); i++) {
                inferenceBuffer[i] = audioAccumulator.get(i);
            }
            
            // Crucial: Just add to queue and clear local recording buffer immediately
            processingQueue.add(inferenceBuffer);
            audioAccumulator.clear();
            silenceCounter = 0;
            logger.info("WhisperLib: Phrase queued. Current queue depth: {}", processingQueue.size());
        }
    }
    
    private static float calculateRMS(float[] audio) {
        float sum = 0;
        for (float f : audio) sum += f * f;
        return (float) Math.sqrt(sum / audio.length);
    }
    
    // NEW: The bridge between Java Audio and Whisper AI
    private static float[] convertToFloat(byte[] bytes, int length) {
        float[] floats = new float[length / 2];
        for (int i = 0; i < floats.length; i++) {
            int low = bytes[i * 2] & 0xff;
            int high = bytes[i * 2 + 1] & 0xff;
            short sample = (short) ((high << 8) | low);
            floats[i] = sample / 32768.0f;
        }
        return floats;
    }
    
    public static void stopListening() {
        isListening = false;
        WhisperLib.showToast("WhisperLib", "Stopped listening.");
    }
    
    public static boolean isListening() {
        return isListening;
    }
    
    public static void loadConfig() {
        setVolumeThreshold(Config.THRESHOLD.get().floatValue());
        setSilenceTimeout(Config.TIMEOUT.get());
    }
    
    public static float getLastRms() { return lastRms; }
    public static float getVolumeThreshold() { return VOLUME_THRESHOLD; }
    public static void setVolumeThreshold(float val) {
        VOLUME_THRESHOLD = val;
        Config.THRESHOLD.set((double) val);
    }
    public static int getSilenceTimeout() { return SILENCE_TIMEOUT_MS; }
    public static void setSilenceTimeout(int val) {
        SILENCE_TIMEOUT_MS = val;
        Config.TIMEOUT.set(val);
    }
}