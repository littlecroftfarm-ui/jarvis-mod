package com.jarvis;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Settings stored in .minecraft/config/jarvis.json (created on first launch). */
public class JarvisConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public String openai_api_key = "";
    public String chat_model = "gpt-4o-mini";
    public String transcription_model = "whisper-1";
    public String tts_model = "tts-1";
    /** alloy, ash, coral, echo, fable, onyx, nova, sage, shimmer */
    public String tts_voice = "onyx";
    /** Spoken as soon as you say "Jarvis". */
    public String acknowledgement = "Yes, sir.";
    /** If true, only respond when the speech starts with "Jarvis". */
    public boolean require_wake_word = true;
    public String system_prompt =
            "You are Jarvis, a concise voice assistant inside Minecraft. "
            + "Answer in one or two short sentences, plain text only, no markdown.";

    public static JarvisConfig load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("jarvis.json");
        JarvisConfig cfg = new JarvisConfig();
        try {
            if (Files.exists(path)) {
                cfg = GSON.fromJson(Files.readString(path), JarvisConfig.class);
                if (cfg == null) cfg = new JarvisConfig();
            }
            Files.writeString(path, GSON.toJson(cfg)); // writes defaults / new fields
        } catch (Exception e) {
            JarvisClient.LOGGER.error("Could not read/write jarvis.json", e);
        }
        return cfg;
    }

    public String apiKey() {
        if (openai_api_key != null && !openai_api_key.isBlank()) return openai_api_key.trim();
        String env = System.getenv("OPENAI_API_KEY");
        return env == null ? "" : env.trim();
    }
}
