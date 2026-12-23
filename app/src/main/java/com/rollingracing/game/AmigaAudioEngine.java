package com.rollingracing.game;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 4-channel Paula-style Amiga 1200 synthesized audio engine:
 * - Bouncy menu chip-tune
 * - Ponza: banjo/country drums
 * - Goldstone: chamber strings/flutes
 * - Suora: 90s Eurodance/yuppie synth
 * - Dedicated SFX for engines, turbo, oil spin, seagull, gas ding, crowd, horn, fanfare
 */
public class AmigaAudioEngine {
    private static final int SR = 22050;
    private volatile boolean enabled = true;
    private volatile boolean musicRunning = false;
    private volatile int musicMode = -1; // -1 menu, 0 ponza, 1 goldstone, 2 suora, 3 podium
    private Thread musicThread;
    private final ExecutorService sfx = Executors.newCachedThreadPool();

    public void setEnabled(boolean en) {
        enabled = en;
        if (!en) stopMusic();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void startMusic(int mode) {
        musicMode = mode;
        if (!enabled) return;
        if (musicRunning) return;
        musicRunning = true;
        musicThread = new Thread(() -> {
            int step = 0;
            // Frequencies in Hz
            double[] menuLead = {523.25, 659.25, 783.99, 1046.5, 783.99, 659.25, 587.33, 783.99};
            double[] menuBass = {130.81, 130.81, 196.00, 196.00, 146.83, 146.83, 196.00, 130.81};

            double[] ponzaBanjo = {293.66, 369.99, 440.00, 587.33, 440.00, 369.99, 329.63, 440.00};
            double[] ponzaBass  = {146.83, 0, 220.00, 0, 146.83, 0, 196.00, 220.00};

            double[] goldFlute  = {587.33, 739.99, 880.00, 739.99, 659.25, 783.99, 987.77, 880.00};
            double[] goldBass   = {146.83, 146.83, 220.00, 220.00, 164.81, 164.81, 196.00, 220.00};

            double[] suoraLead  = {523.25, 523.25, 783.99, 622.25, 698.46, 698.46, 1046.5, 783.99};
            double[] suoraBass  = {130.81, 196.00, 130.81, 155.56, 174.61, 261.63, 174.61, 196.00};

            double[] podLead    = {523.25, 659.25, 783.99, 1046.5, 783.99, 1046.5, 1174.66, 1046.5};
            double[] podBass    = {130.81, 196.00, 261.63, 196.00, 130.81, 196.00, 293.66, 261.63};

            while (musicRunning && enabled) {
                int m = musicMode;
                double[] lead = m == 0 ? ponzaBanjo : m == 1 ? goldFlute : m == 2 ? suoraLead : m == 3 ? podLead : menuLead;
                double[] bass = m == 0 ? ponzaBass  : m == 1 ? goldBass  : m == 2 ? suoraBass : m == 3 ? podBass : menuBass;
                int idx = step % lead.length;
                int ms = (m == 2) ? 145 : (m == 0 ? 165 : 195);
                int leadWave = (m == 0) ? 2 : (m == 1 ? 3 : 0);
                int bassWave = (m == 2) ? 1 : 2;
                boolean drum = (m == 0 && step % 2 == 1) || (m == 2 && step % 2 == 0);
                playPaulaStep(lead[idx], bass[idx], ms, leadWave, bassWave, drum);
                step++;
            }
        });
        musicThread.setDaemon(true);
        musicThread.start();
    }

    public void stopMusic() {
        musicRunning = false;
        if (musicThread != null) {
            try { musicThread.interrupt(); } catch (Exception ignored) {}
            musicThread = null;
        }
    }

    public void playEngine(int trackId, boolean turbo) {
        if (!enabled) return;
        float vol = turbo ? 0.34f : 0.17f;
        sfx.execute(() -> {
            if (trackId == 0) {
                // Muscle car roar
                playTone(82, 130, vol, 1, 118);
                playTone(112, 150, vol * 0.8f, 4, 72);
            } else if (trackId == 1) {
                // Vintage putter
                playTone(125, 110, vol, 2, 145);
                playTone(105, 130, vol * 0.7f, 3, 95);
            } else {
                // F1 scream
                playTone(260, 120, vol, 1, 540);
                playTone(420, 140, vol * 0.6f, 0, 620);
            }
        });
    }

    public void playStartGreen(int trackId) {
        if (!enabled) return;
        sfx.execute(() -> {
            // Crowd cheer + vuvuzela + lights go
            playNoiseBurst(420, 0.22f);
            playTone(233, 450, 0.26f, 1, 220);
            playTone(523.25, 160, 0.24f, 0, 523.25);
            playTone(659.25, 160, 0.24f, 0, 659.25);
            playTone(1046.5, 360, 0.28f, 0, 1046.5);
        });
    }

    public void playOilSpin() {
        if (!enabled) return;
        sfx.execute(() -> {
            // Skidding swiiissssshhhh + carousel whhoooommm
            playNoiseBurst(260, 0.25f);
            playTone(760, 180, 0.22f, 1, 210);
            playTone(240, 260, 0.24f, 1, 680);
            playTone(680, 260, 0.20f, 1, 220);
        });
    }

    public void playSeagullTakeoff() {
        if (!enabled) return;
        sfx.execute(() -> {
            playTone(1450, 90, 0.22f, 1, 1950);
            playTone(1200, 120, 0.20f, 1, 880);
            playNoiseBurst(160, 0.12f);
        });
    }

    public void playSeagullHit() {
        if (!enabled) return;
        sfx.execute(() -> {
            playNoiseBurst(120, 0.30f);
            playTone(520, 120, 0.22f, 2, 260);
        });
    }

    public void playGasDing() {
        if (!enabled) return;
        sfx.execute(() -> {
            playTone(1318.5, 85, 0.24f, 3, 1318.5);
            playTone(1760.0, 210, 0.26f, 3, 1760.0);
        });
    }

    public void playHorn() {
        if (!enabled) return;
        sfx.execute(() -> {
            playTone(392.0, 120, 0.22f, 0, 369.99);
            playTone(493.88, 120, 0.18f, 0, 466.16);
        });
    }

    public void playLastLapAirhorn() {
        if (!enabled) return;
        sfx.execute(() -> {
            playTone(440.0, 190, 0.28f, 1, 466.16);
            playTone(587.33, 340, 0.30f, 1, 622.25);
        });
    }

    public void playCrowdStraight(int trackId) {
        if (!enabled) return;
        sfx.execute(() -> {
            if (trackId == 0) {
                playNoiseBurst(240, 0.16f);
                playTone(140, 120, 0.18f, 4, 90);
            } else if (trackId == 1) {
                playTone(1180, 75, 0.13f, 3, 1420);
                playTone(720, 80, 0.12f, 0, 960);
            } else {
                playNoiseBurst(180, 0.12f);
                playTone(660, 120, 0.12f, 3, 780);
            }
        });
    }

    private void playNoiseBurst(int ms, float vol) {
        playTone(400, ms, vol, 4, 220);
    }

    private void playTone(double startFreq, int ms, float vol, int wave, double endFreq) {
        int n = Math.max(1, (int) (SR * (ms / 1000.0)));
        short[] buf = new short[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double f = startFreq + (endFreq - startFreq) * t;
            phase += 2.0 * Math.PI * f / SR;
            double env = Math.min(1.0, i / 90.0) * Math.min(1.0, (n - i) / 160.0);
            double s;
            if (wave == 0) s = Math.sin(phase) >= 0 ? 0.72 : -0.72; // square
            else if (wave == 1) s = 2.0 * ((phase / (2.0 * Math.PI)) % 1.0) - 1.0; // saw
            else if (wave == 2) s = Math.sin(phase) * 0.7 + Math.sin(phase * 2.0) * 0.3; // triangle/plucked
            else if (wave == 3) s = Math.sin(phase); // sine/flute
            else s = Math.random() * 2.0 - 1.0; // noise
            buf[i] = (short) (s * vol * env * Short.MAX_VALUE);
        }
        writePcm(buf, ms);
    }

    private void playPaulaStep(double leadFreq, double bassFreq, int ms, int lWave, int bWave, boolean drum) {
        int n = Math.max(1, (int) (SR * (ms / 1000.0)));
        short[] buf = new short[n];
        double pL = 0, pB = 0;
        for (int i = 0; i < n; i++) {
            double env = Math.min(1.0, i / 80.0) * Math.min(1.0, (n - i) / 180.0);
            double l = 0;
            if (leadFreq > 0) {
                pL += 2.0 * Math.PI * leadFreq / SR;
                if (lWave == 0) l = Math.sin(pL) >= 0 ? 0.65 : -0.65;
                else if (lWave == 2) l = (Math.abs((pL / Math.PI) % 2.0 - 1.0) * 2.0 - 1.0);
                else l = Math.sin(pL);
            }
            double b = 0;
            if (bassFreq > 0) {
                pB += 2.0 * Math.PI * bassFreq / SR;
                b = (bWave == 1) ? (2.0 * ((pB / (2.0 * Math.PI)) % 1.0) - 1.0) : Math.sin(pB);
            }
            double d = (drum && i < n / 4) ? (Math.random() * 2.0 - 1.0) * 0.65 : 0;
            double mix = (l * 0.085 + b * 0.075 + d * 0.06) * env;
            buf[i] = (short) (Math.max(-1.0, Math.min(1.0, mix)) * Short.MAX_VALUE);
        }
        writePcm(buf, ms);
    }

    private void writePcm(short[] buf, int ms) {
        try {
            AudioTrack at = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
                .setAudioFormat(new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SR)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build())
                .setBufferSizeInBytes(buf.length * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build();
            at.write(buf, 0, buf.length);
            at.play();
            Thread.sleep(Math.max(12, ms));
            at.stop();
            at.release();
        } catch (Exception ignored) {}
    }
}
