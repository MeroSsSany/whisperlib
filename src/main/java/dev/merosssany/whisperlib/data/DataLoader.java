package dev.merosssany.whisperlib.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.merosssany.whisperlib.VoiceManager;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.FileWriter;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class DataLoader {
    private static final Map<String, Path> models = new ConcurrentHashMap<>();
    private static final Path config = FMLPaths.CONFIGDIR.get().resolve("whisper");
    private static final Logger logger = LogUtils.getLogger();
    
    private static Path selectedPath;
    private static String selected;
    private static int refresh;
    
    public static final AtomicLong downloadedBytes = new AtomicLong(0);
    public static final AtomicLong totalSize = new AtomicLong(0);
    
    public static void register(String version, Path model) {
        models.put(version, model);
    }
    
    public static void startDownload(String modelName, String url, Runnable onComplete, Runnable onFailure) {
        new Thread(() -> {
            try {
                Path targetFile = config.resolve(modelName);
                
                FileDownloader.prepareForDownload();
                
                // Download directly to the destination (No Unzip needed!)
                FileDownloader.DownloadTask task = FileDownloader.createTask(url, config, false, Path.of(modelName + ".bin"));
                FileDownloader.processTask(task, new CountDownLatch(1));
                
                register(modelName, targetFile);
                save();
                FileDownloader.stopTracking();
                
                onComplete.run();
            } catch (Exception e) {
                logger.error("Failed to download Whisper model", e);
                onFailure.run();
            }
        }).start();
    }
    
    public static void save() {
        if (selected == null) {
            selected = "none";
        }
        Config.SELECTED_MODEL.set(selected);
        
        // 2. Ensure the list doesn't contain nulls
        List<String> toSave = new ArrayList<>(models.keySet());
        
        // Double check: Forge's ConfigValue.set() fails if the object itself is null
        Config.DOWNLOADED_MODELS.set(toSave);
        
        Config.SPEC.save();
    }
    
    public static void markModelAsDownloaded(String modelName) {
        // 1. Get current list from the config
        // Note: Forge returns a List<? extends String>, so we copy it to a modifiable ArrayList
        List<String> currentList = new ArrayList<>(Config.DOWNLOADED_MODELS.get());
        
        // 2. Add entry if missing
        if (!currentList.contains(modelName)) {
            currentList.add(modelName);
            
            // 3. Update the config value
            Config.DOWNLOADED_MODELS.set(currentList);
            // We don't necessarily need to save every time if we call save() at the end
        }
    }
    
    public static void loadFromConfig() {
        List<String> downloaded = new ArrayList<>(Config.DOWNLOADED_MODELS.get());
        List<String> validModels = new ArrayList<>();
        
        refresh = Config.REFRESH_TIME.get();
        
        for (String name : downloaded) {
            Path modelFilePath = config.resolve(name.endsWith(".bin") ? name : name + ".bin");
            if (Files.exists(modelFilePath)) {
                register(name, modelFilePath);
                validModels.add(name);
            }
        }
        
        // Clean up the config if folders were manually deleted
        if (validModels.size() != downloaded.size()) {
            Config.DOWNLOADED_MODELS.set(validModels);
            Config.SPEC.save();
        }
        
        // Set the initial selection from config
        selected = Config.SELECTED_MODEL.get();
        select(selected);
        
        if (!selected.toLowerCase().contains("none")) VoiceManager.init();
        
        VoiceManager.loadConfig();
    }
    
    public static Path getSelectedPath() {
        return selectedPath;
    }
    
    public static String getSelected() {
        return selected;
    }
    
    public static void select(String model) {
        if (model == null || model.equalsIgnoreCase("none") || model.isEmpty()) {
            selectedPath = null;
            selected = "none";
            return; // Exit early safely
        }
        
        Path path = models.get(model);
        if (path != null) selectedPath = path;
        else {
            // Log a warning instead of crashing
            logger.warn("WhisperLib: Configured model '{}' not found. Resetting to none.", model);
            selected = "none";
            selectedPath = null;
        }
        
        selected = model;
    }
    
    public static void fetchOnlineModels(Consumer<List<WhisperModel>> callback, Consumer<Throwable> onFailure) {
        CompletableFuture.runAsync(() -> {
            try {
                URL url = new URL("https://huggingface.co/api/models/ggerganov/whisper.cpp/tree/main");
                String jsonContent;
                try (Scanner scanner = new Scanner(url.openStream(), StandardCharsets.UTF_8)) {
                    jsonContent = scanner.useDelimiter("\\A").next();
                }
                
                FileWriter writer = new FileWriter(config.resolve("manifest.json").toFile());
                writer.write(jsonContent);
                writer.close();
                
                JsonArray array = JsonParser.parseString(jsonContent).getAsJsonArray();
                List<WhisperModel> models = getWhisperModelList(array);
                callback.accept(models);
                
            } catch (Exception e) {
                onFailure.accept(e);
            }
        });
    }
    
    private static List<WhisperModel> getWhisperModelList(JsonArray array) {
        List<WhisperModel> models = new ArrayList<>();
        
        for (JsonElement element : array) {
            JsonObject obj = element.getAsJsonObject();
            String path = obj.get("path").getAsString();
            
            // Only grab the actual model files, skip readme, scripts, etc.
            if (path.startsWith("ggml-") && path.endsWith(".bin")) {
                String downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/" + path;
                long size = obj.get("size").getAsLong();
                String sizeText = (size / 1024 / 1024) + " MB";
                
                models.add(new WhisperModel(path, downloadUrl, sizeText));
            }
        }
        return models;
    }
    
    private static List<WhisperModel> getWhisperModels(JsonArray array) {
        List<WhisperModel> models = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("path")) {
                String path = obj.get("path").getAsString();
                if (path.endsWith(".bin")) {
                    models.add(new WhisperModel(
                            path,
                            "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/" + path,
                            obj.has("size") ? (obj.get("size").getAsLong() / 1024 / 1024) + " MB" : "Unknown"
                    ));
                }
            }
        }
        return models;
    }
    
    public static boolean isModelDownloaded(String name) {
        return models.get(name) != null;
    }
    
    public static void getOnlineModels(Consumer<List<WhisperModel>> callback, Consumer<Throwable> onFailure) {
        Path file = config.resolve("manifest.json");
        
        if (Files.exists(file)) {
            try {
                Instant fileInstant = Files.getLastModifiedTime(file).toInstant();
                Instant now = Instant.now();
                
                // Calculate the duration between them
                Duration age = Duration.between(fileInstant, now);
                
                boolean b = age.toDays() >= refresh;
                
                if (!(refresh > 0 && b)) {
                    JsonElement element = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                    
                    if (element instanceof JsonArray array) {
                        List<WhisperModel> models = getWhisperModels(array);
                        
                        callback.accept(models);
                        return;
                        
                    } else {
                        logger.warn("Unable to parse a model. Getting from URL...");
                    }
                }
                
            } catch (IOException e) {
                logger.error("WhisperLib: Cached manifest is corrupted. Re-fetching from source.", e);
            }
        }
        
        fetchOnlineModels(callback, onFailure);
    }
    
    public record WhisperModel(
            String name,
            String url,
            String sizeText
    ) {
    }
}
