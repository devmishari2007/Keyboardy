package com.defha.keyboard;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Key-press sounds synthesized in code (no audio files copied from anywhere).
 *  Styles: 1 click, 2 soft, 3 deep, 4 wood/tock, 5 system keypress effect. */
public final class Sounds {
    private static final int SAMPLE_RATE = 44100;
    private final AudioManager audioManager;
    private final AudioTrack[] tracks = new AudioTrack[5]; // index by style 1..4 (+unused 0)

    public Sounds(Context ctx) {
        audioManager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
    }

    public void play(int style, int volumePct) {
        if (style <= 0 || volumePct <= 0) return;
        try {
            if (style == 5) {
                if (audioManager != null)
                    audioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD,
                            volumePct / 100f);
                return;
            }
            AudioTrack track = tracks[style];
            if (track == null) {
                track = build(style);
                tracks[style] = track;
            }
            if (track == null) return;
            track.setVolume(volumePct / 100f);
            track.stop();
            track.reloadStaticData();
            track.play();
        } catch (Exception ignored) {
            // sound must never break typing
        }
    }

    public void release() {
        for (int i = 0; i < tracks.length; i++) {
            if (tracks[i] != null) {
                try { tracks[i].release(); } catch (Exception ignored) { }
                tracks[i] = null;
            }
        }
    }

    private AudioTrack build(int style) {
        double durationMs;
        double freq;
        double noiseMix;
        double decay;
        switch (style) {
            case 2: durationMs = 45; freq = 1250; noiseMix = 0.25; decay = 90; break;   // soft
            case 3: durationMs = 70; freq = 620; noiseMix = 0.35; decay = 60; break;    // deep
            case 4: durationMs = 90; freq = 320; noiseMix = 0.08; decay = 45; break;    // wood
            default: durationMs = 35; freq = 2100; noiseMix = 0.55; decay = 140; break; // click
        }
        int samples = (int) (SAMPLE_RATE * durationMs / 1000.0);
        short[] pcm = new short[samples];
        long seed = 1234567L + style;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) SAMPLE_RATE;
            double env = Math.exp(-decay * t);
            double tone = Math.sin(2 * Math.PI * freq * t)
                    + 0.4 * Math.sin(2 * Math.PI * freq * 2.01 * t);
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            double noise = ((seed >>> 33) / (double) (1L << 31)) - 1.0;
            double v = env * ((1 - noiseMix) * tone * 0.7 + noiseMix * noise);
            v = Math.max(-1, Math.min(1, v));
            pcm[i] = (short) (v * 26000);
        }
        try {
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(pcm.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            track.write(pcm, 0, pcm.length);
            return track;
        } catch (Exception e) {
            return null;
        }
    }
}
