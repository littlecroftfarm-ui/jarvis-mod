package com.jarvis;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/** Speech-to-text and chat completion via the OpenAI API. */
public class AiClient {
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private final JarvisConfig cfg;

    public AiClient(JarvisConfig cfg) { this.cfg = cfg; }

    public String transcribe(byte[] wav) throws Exception {
        String boundary = "----jarvis" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        field(body, boundary, "model", cfg.transcription_model);
        field(body, boundary, "language", "en");
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; "
                + "filename=\"speech.wav\"\r\nContent-Type: audio/wav\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8));
        body.write(wav);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/audio/transcriptions"))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + cfg.apiKey())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        JsonObject json = send(req);
        return json.get("text").getAsString().trim();
    }

    public String ask(String question) throws Exception {
        JsonObject sys = new JsonObject();
        sys.addProperty("role", "system");
        sys.addProperty("content", cfg.system_prompt);
        JsonObject user = new JsonObject();
        user.addProperty("role", "user");
        user.addProperty("content", question);
        JsonArray messages = new JsonArray();
        messages.add(sys);
        messages.add(user);
        JsonObject payload = new JsonObject();
        payload.addProperty("model", cfg.chat_model);
        payload.add("messages", messages);

        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/chat/completions"))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + cfg.apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();
        JsonObject json = send(req);
        return json.getAsJsonArray("choices").get(0).getAsJsonObject()
                .getAsJsonObject("message").get("content").getAsString().trim();
    }

    /** Text-to-speech. Returns raw PCM: 24kHz, 16-bit signed little-endian, mono. */
    public byte[] speak(String text) throws Exception {
        JsonObject payload = new JsonObject();
        payload.addProperty("model", cfg.tts_model);
        payload.addProperty("voice", cfg.tts_voice);
        payload.addProperty("input", text);
        payload.addProperty("response_format", "pcm");

        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/audio/speech"))
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + cfg.apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();
        HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() / 100 != 2) {
            throw new RuntimeException("TTS error " + res.statusCode() + ": "
                    + new String(res.body(), StandardCharsets.UTF_8));
        }
        return res.body();
    }

    private JsonObject send(HttpRequest req) throws Exception {
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            String msg = res.body();
            try {
                msg = JsonParser.parseString(res.body()).getAsJsonObject()
                        .getAsJsonObject("error").get("message").getAsString();
            } catch (Exception ignored) {}
            throw new RuntimeException("API error " + res.statusCode() + ": " + msg);
        }
        return JsonParser.parseString(res.body()).getAsJsonObject();
    }

    private static void field(ByteArrayOutputStream out, String boundary, String name, String value) throws Exception {
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name
                + "\"\r\n\r\n" + value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }
}
