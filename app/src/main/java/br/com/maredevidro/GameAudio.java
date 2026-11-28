package br.com.maredevidro;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

final class GameAudio {
    enum Cue { CLICK, SCAN, ALERT, COUNCIL, SUCCESS, LOSS, AMBIENCE }
    private static final int RATE = 22050;
    private final SoundPool pool = new SoundPool.Builder().setMaxStreams(6)
        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).build();
    private final int[] samples = new int[Cue.values().length];
    private final Set<Integer> ready = new HashSet<>();
    private boolean enabled;
    private boolean active;
    private boolean closed;
    private int loop;

    GameAudio(Context context, boolean enabled) {
        this.enabled = enabled;
        pool.setOnLoadCompleteListener((soundPool, sampleId, status) -> {
            if (closed || status != 0) return;
            ready.add(sampleId);
            updateLoop();
        });
        for (Cue cue : Cue.values()) {
            File file = null;
            try {
                file = File.createTempFile("mare-", ".wav", context.getCacheDir());
                try (FileOutputStream stream = new FileOutputStream(file)) {
                    stream.write(synthesize(cue));
                }
                samples[cue.ordinal()] = pool.load(file.getAbsolutePath(), 1);
            } catch (IOException ignored) {
                // Audio stays optional if the private cache is unavailable.
            } finally {
                if (file != null) file.delete();
            }
        }
    }

    void enable(boolean enable) {
        enabled = enable;
        updateLoop();
    }

    void active(boolean active) {
        this.active = active;
        if (!active) pool.autoPause();
        else pool.autoResume();
        updateLoop();
    }

    private void updateLoop() {
        int sample = samples[Cue.AMBIENCE.ordinal()];
        if (loop != 0 && (!active || !enabled)) {
            pool.stop(loop);
            loop = 0;
        } else if (loop == 0 && active && enabled && ready.contains(sample)) {
            loop = pool.play(sample, .48f, .48f, 1, -1, 1);
        }
    }

    void play(Cue cue) {
        int sample = samples[cue.ordinal()];
        if (enabled && active && ready.contains(sample)) pool.play(sample, .74f, .74f, 2, 0, 1);
    }

    void close() {
        closed = true;
        pool.release();
    }

    private static byte[] synthesize(Cue cue) {
        float[] frequencies;
        float segment;
        switch (cue) {
            case SCAN: frequencies = new float[]{262, 416, 524}; segment = .085f; break;
            case ALERT: frequencies = new float[]{198, 135, 198, 135}; segment = .185f; break;
            case COUNCIL: frequencies = new float[]{174, 261, 349}; segment = .17f; break;
            case SUCCESS: frequencies = new float[]{294, 392, 494, 587}; segment = .13f; break;
            case LOSS: frequencies = new float[]{290, 229, 174}; segment = .19f; break;
            case AMBIENCE: frequencies = new float[]{44}; segment = 6; break;
            default: frequencies = new float[]{310}; segment = .075f; break;
        }
        int count = (int) (RATE * segment * frequencies.length);
        ByteBuffer wave = ByteBuffer.allocate(44 + count * 2).order(ByteOrder.LITTLE_ENDIAN);
        wave.putInt(0x46464952).putInt(36 + count * 2).putInt(0x45564157);
        wave.putInt(0x20746D66).putInt(16).putShort((short) 1).putShort((short) 1);
        wave.putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16);
        wave.putInt(0x61746164).putInt(count * 2);
        Random noise = new Random(779);
        double drift = 0;
        for (int i = 0; i < count; i++) {
            double time = (double) i / RATE;
            double pulse = 2 * Math.PI * time;
            if (cue == Cue.AMBIENCE) {
                double fade = .75 - .25 * Math.cos(pulse / 6);
                drift = drift * .997 + (noise.nextFloat() - .5) * .003;
                wave.putShort((short) (1200 * fade * (Math.sin(pulse * 44) * .45
                    + Math.sin(pulse * 59) * .25 + Math.sin(pulse * 88 + .6 * Math.sin(pulse / 3)) * .2
                    + drift * 9)));
            } else {
                int index = Math.min(frequencies.length - 1, (int) (time / segment));
                double local = time - index * segment;
                double envelope = Math.min(1, local / .012) * Math.pow(Math.max(0, 1 - local / segment), 1.45);
                double angle = 2 * Math.PI * local * frequencies[index];
                wave.putShort((short) (6500 * envelope * (Math.sin(angle) * .72 + Math.sin(angle * 2.01) * .23)));
            }
        }
        return wave.array();
    }
}
