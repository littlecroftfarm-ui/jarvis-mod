package com.jarvis;

import javax.sound.sampled.*;

/** Plays raw PCM (24kHz, 16-bit, mono, little-endian) on your local speakers only. */
public class Speaker {
    private static final AudioFormat FORMAT = new AudioFormat(24000f, 16, 1, true, false);

    public static void play(byte[] pcm) throws Exception {
        try (SourceDataLine line = AudioSystem.getSourceDataLine(FORMAT)) {
            line.open(FORMAT);
            line.start();
            line.write(pcm, 0, pcm.length);
            line.drain();
        }
    }
}
