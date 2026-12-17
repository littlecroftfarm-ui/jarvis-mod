package com.jarvis;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class JarvisClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("jarvis");
    // Matches "Jarvis", "Hey Jarvis", "Hey, Jarvis," etc. at the start of the speech.
    private static final Pattern WAKE = Pattern.compile("^\\W*(?:hey\\W+|ok\\W+|okay\\W+)?jarvis\\b\\W*", Pattern.CASE_INSENSITIVE);

    private JarvisConfig config;
    private AiClient ai;
    private final MicRecorder mic = new MicRecorder();
    private KeyMapping talkKey;
    private boolean recording = false;

    @Override
    public void onInitializeClient() {
        config = JarvisConfig.load();
        ai = new AiClient(config);

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("jarvis", "main"));
        talkKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.jarvis.talk", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category));

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft mc) {
        if (mc.player == null) return;

        if (talkKey.isDown() && !recording) {
            if (config.apiKey().isEmpty()) {
                error(mc, "No API key. Put it in config/jarvis.json or set OPENAI_API_KEY.");
                return;
            }
            if (mic.start()) {
                recording = true;
                mc.player.displayClientMessage(Component.literal("Jarvis is listening...").withStyle(ChatFormatting.AQUA), true);
            } else {
                error(mc, "Could not open your microphone.");
            }
        } else if (!talkKey.isDown() && recording) {
            recording = false;
            byte[] wav = mic.stop();
            if (wav == null) return;
            mc.player.displayClientMessage(Component.literal("Jarvis is thinking...").withStyle(ChatFormatting.GRAY), true);
            handle(mc, wav);
        } else if (recording) {
            mc.player.displayClientMessage(Component.literal("Jarvis is listening...").withStyle(ChatFormatting.AQUA), true);
        }
    }

    private void handle(Minecraft mc, byte[] wav) {
        CompletableFuture.runAsync(() -> {
            try {
                String heard = ai.transcribe(wav);
                if (heard.isBlank()) return;

                String question = heard;
                boolean wakeHeard = false;
                Matcher m = WAKE.matcher(heard);
                if (m.find()) {
                    wakeHeard = true;
                    question = heard.substring(m.end()).trim();
                } else if (config.require_wake_word) {
                    LOGGER.info("Ignored (no wake word): {}", heard);
                    return;
                }
                LOGGER.info("Question: {}", question);

                // Start thinking about the answer while "Yes, sir." plays.
                final String q = question;
                CompletableFuture<String> answerFuture = question.isBlank() ? null
                        : CompletableFuture.supplyAsync(() -> {
                            try { return ai.ask(q); } catch (Exception e) { throw new RuntimeException(e); }
                        });

                if (wakeHeard) Speaker.play(acknowledgement());
                if (answerFuture == null) return;

                String answer;
                try {
                    answer = answerFuture.get();
                } catch (java.util.concurrent.ExecutionException e) {
                    throw e.getCause() instanceof Exception ex ? ex : e;
                }
                LOGGER.info("Answer: {}", answer);
                Speaker.play(ai.speak(answer));
            } catch (Exception e) {
                LOGGER.error("Jarvis failed", e);
                error(mc, e.getMessage());
            }
        });
    }

    private byte[] ackAudio;

    /** "Yes, sir." spoken once via TTS, then cached so later replies are instant. */
    private synchronized byte[] acknowledgement() throws Exception {
        if (ackAudio == null) ackAudio = ai.speak(config.acknowledgement);
        return ackAudio;
    }

    /** Errors only: shown in the action bar above the hotbar (not in chat). */
    private static void error(Minecraft mc, String text) {
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.displayClientMessage(
                        Component.literal("Jarvis error: " + text).withStyle(ChatFormatting.RED), true);
            }
        });
    }
}
