package com.syncroom.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class DemoAudioGenerator {

    private static final int SAMPLE_RATE = 22050;
    private final Path storageDir;

    public DemoAudioGenerator(@Value("${app.audio.storage-dir}") String storageDir) {
        this.storageDir = Path.of(storageDir).toAbsolutePath().normalize();
    }

    public Path getStorageDir() {
        return storageDir;
    }

    public void ensureDemoTrackFile(String filename, double[] chordRoots, double bpm, int durationSeconds) throws IOException {
        Files.createDirectories(storageDir);
        Path target = storageDir.resolve(filename);
        if (Files.exists(target) && Files.size(target) > 44) {
            return;
        }
        byte[] wav = synthesizeLoopWav(chordRoots, bpm, durationSeconds);
        Files.write(target, wav);
    }

    private byte[] synthesizeLoopWav(double[] chordRoots, double bpm, int durationSeconds) throws IOException {
        int totalSamples = SAMPLE_RATE * durationSeconds;
        int dataLength = totalSamples * 2;
        ByteArrayOutputStream out = new ByteArrayOutputStream(44 + dataLength);

        // RIFF WAV header (16-bit PCM mono)
        ByteBuffer header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        header.put(new byte[]{'R', 'I', 'F', 'F'});
        header.putInt(36 + dataLength);
        header.put(new byte[]{'W', 'A', 'V', 'E'});
        header.put(new byte[]{'f', 'm', 't', ' '});
        header.putInt(16);
        header.putShort((short) 1); // PCM
        header.putShort((short) 1); // mono
        header.putInt(SAMPLE_RATE);
        header.putInt(SAMPLE_RATE * 2);
        header.putShort((short) 2);
        header.putShort((short) 16);
        header.put(new byte[]{'d', 'a', 't', 'a'});
        header.putInt(dataLength);
        out.write(header.array());

        double beatDuration = 60.0 / bpm;
        double barDuration = beatDuration * 4.0;
        byte[] sampleBytes = new byte[2];
        ByteBuffer sb = ByteBuffer.wrap(sampleBytes).order(ByteOrder.LITTLE_ENDIAN);

        for (int i = 0; i < totalSamples; i++) {
            double t = (double) i / SAMPLE_RATE;
            int barIdx = ((int) (t / barDuration)) % chordRoots.length;
            double root = chordRoots[barIdx];
            double beatPos = (t % beatDuration) / beatDuration;
            double stepPos = (t % (beatDuration / 2.0)) / (beatDuration / 2.0);

            // Warm electric-piano triad + sub bass + soft arpeggio + gentle pulse
            double pad = 0.28 * Math.sin(2 * Math.PI * root * t)
                       + 0.18 * Math.sin(2 * Math.PI * (root * 1.25) * t)
                       + 0.16 * Math.sin(2 * Math.PI * (root * 1.5) * t);
            double bass = 0.22 * Math.sin(2 * Math.PI * (root * 0.5) * t) * Math.exp(-2.2 * beatPos);
            double arpFreq = root * (1.0 + 0.5 * ((int) (t / (beatDuration / 2.0)) % 3));
            double arp = 0.14 * Math.sin(2 * Math.PI * arpFreq * 2.0 * t) * Math.exp(-4.5 * stepPos);
            double kick = 0.22 * Math.sin(2 * Math.PI * (55.0 + 90.0 * Math.exp(-18.0 * beatPos)) * beatPos)
                        * Math.exp(-8.0 * beatPos);

            // Fade in/out at boundaries
            double env = 1.0;
            if (t < 0.08) env = t / 0.08;
            if (t > durationSeconds - 0.5) env = Math.max(0.0, (durationSeconds - t) / 0.5);

            double mixed = Math.tanh((pad + bass + arp + kick) * 0.75) * env;
            short pcm = (short) (mixed * 28000);
            sb.clear();
            sb.putShort(pcm);
            out.write(sampleBytes);
        }
        return out.toByteArray();
    }
}
