package com.jarvis;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/** Records the default microphone until stop() is called, returns WAV bytes. */
public class MicRecorder {
    private static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);

    private TargetDataLine line;
    private Thread thread;
    private final ByteArrayOutputStream pcm = new ByteArrayOutputStream();
    private volatile boolean running;

    public synchronized boolean start() {
        if (running) return true;
        try {
            line = AudioSystem.getTargetDataLine(FORMAT);
            line.open(FORMAT);
            line.start();
        } catch (Exception e) {
            JarvisClient.LOGGER.error("Could not open microphone", e);
            return false;
        }
        pcm.reset();
        running = true;
        thread = new Thread(() -> {
            byte[] buf = new byte[4096];
            while (running) {
                int n = line.read(buf, 0, buf.length);
                if (n > 0) pcm.write(buf, 0, n);
            }
        }, "Jarvis-Mic");
        thread.setDaemon(true);
        thread.start();
        return true;
    }

    /** @return WAV file bytes, or null if nothing useful was recorded. */
    public synchronized byte[] stop() {
        if (!running) return null;
        running = false;
        try { thread.join(500); } catch (InterruptedException ignored) {}
        line.stop();
        line.close();

        byte[] data = pcm.toByteArray();
        if (data.length < 16000 * 2 / 4) return null; // under 0.25s, ignore

        try {
            AudioInputStream ais = new AudioInputStream(
                    new ByteArrayInputStream(data), FORMAT, data.length / FORMAT.getFrameSize());
            ByteArrayOutputStream wav = new ByteArrayOutputStream();
            AudioSystem.write(ais, AudioFileFormat.Type.WAVE, wav);
            return wav.toByteArray();
        } catch (Exception e) {
            JarvisClient.LOGGER.error("WAV encode failed", e);
            return null;
        }
    }
}
