package com.rollingracing.game;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SoundEngine {
    private static final int SAMPLE_RATE = 22050;
    private volatile boolean enabled = true;
    private volatile boolean playingMusic = false;
    private volatile int currentTrack = -1; // -1 menu, 0 ponza, 1 goldstone, 2 suora
    private Thread musicThread;
    private final ExecutorService sfxPool = Executors.newCachedThreadPool();

    public void setEnabled(boolean en) {
        this.enabled = en;
        if (!en) stopMusic();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void startMusic(int trackId) {
        currentTrack = trackId;
        if (!enabled) return;
        if (playingMusic) return;
        playingMusic = true;
        musicThread = new Thread(() -> {
            int step = 0;
            double[] menuNotes = {261.6, 329.6, 392.0, 523.3, 392.0, 329.6, 293.7, 392.0};
            double[] ponzaNotes = {196.0, 246.9, 293.7, 392.0, 293.7, 246.9, 220.0, 293.7};
            double[] goldNotes  = {329.6, 392.0, 493.9, 587.3, 493.9, 440.0, 392.0, 329.6};
            double[] suoraNotes = {130.8, 130.8, 196.0, 155.6, 174.6, 174.6, 261.6, 196.0};
            while (playingMusic && enabled) {
                double[] seq = currentTrack == 0 ? ponzaNotes :
                               currentTrack == 1 ? goldNotes :
                               currentTrack == 2 ? suoraNotes : menuNotes;
                double freq = seq[step % seq.length];
                int wave = currentTrack == 0 ? 1 : (currentTrack == 1 ? 2 : 0);
                int ms = currentTrack == 2 ? 150 : 190;
                playToneBlocking(freq, ms, 0.08f, wave);
                step++;
            }
        });
        musicThread.setDaemon(true);
        musicThread.start();
    }

    public void stopMusic() {
        playingMusic = false;
        if (musicThread != null) {
            try { musicThread.interrupt(); } catch (Exception ignored) {}
            musicThread = null;
        }
    }

    public void playSfx(double freq, int ms, float vol, int wave) {
        if (!enabled) return;
        sfxPool.execute(() -> playToneBlocking(freq, ms, vol, wave));
    }

    public void playEngine(int trackId, boolean turbo) {
        float vol = turbo ? 0.25f : 0.13f;
        double f = trackId == 0 ? 95 : (trackId == 1 ? 130 : 240);
        playSfx(f, 180, vol, trackId == 0 ? 1 : 0);
    }

    public void playStartGreen() {
        playSfx(440, 160, 0.22f, 0);
        playSfx(554, 200, 0.22f, 0);
        playSfx(880, 320, 0.25f, 1);
    }

    public void playOilSpin() {
        playSfx(700, 120, 0.18f, 3);
        playSfx(320, 260, 0.20f, 1);
    }

    public void playGasPickup() {
        playSfx(880, 90, 0.20f, 2);
        playSfx(1318, 160, 0.22f, 2);
    }

    public void playSeagull() {
        playSfx(1100, 110, 0.18f, 1);
        playSfx(760, 140, 0.18f, 1);
    }

    public void playHorn() {
        playSfx(392, 120, 0.18f, 0);
    }

    public void playLastLap() {
        playSfx(523, 180, 0.24f, 0);
        playSfx(659, 280, 0.24f, 0);
    }

    private void playToneBlocking(double freq, int durationMs, float volume, int wave) {
        int numSamples = (int) (SAMPLE_RATE * (durationMs / 1000.0));
        if (numSamples <= 0) return;
        short[] samples = new short[numSamples];
        for (int i = 0; i < numSamples; i++) {
            double t = (double) i / SAMPLE_RATE;
            double env = 1.0;
            if (i < 120) env = i / 120.0;
            if (i > numSamples - 200) env = (numSamples - i) / 200.0;
            double v;
            double phase = 2.0 * Math.PI * freq * t;
            if (wave == 0) v = Math.sin(phase) >= 0 ? 0.7 : -0.7; // square
            else if (wave == 1) v = (2.0 * ((freq * t) % 1.0) - 1.0); // saw
            else if (wave == 2) v = Math.sin(phase); // sine
            else v = (Math.random() * 2.0 - 1.0); // noise
            samples[i] = (short) (v * volume * env * Short.MAX_VALUE);
        }
        try {
            AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
                .setAudioFormat(new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build())
                .setBufferSizeInBytes(samples.length * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build();
            track.write(samples, 0, samples.length);
            track.play();
            Thread.sleep(Math.max(10, durationMs));
            track.stop();
            track.release();
        } catch (Exception ignored) {}
    }
}
