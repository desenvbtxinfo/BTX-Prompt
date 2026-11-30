package br.com.btx.prompt;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/** Grava PCM 16 bits mono direto em um arquivo WAV. */
final class WavRecorder {
    private final AudioRecord record;
    private final RandomAccessFile out;
    private final int bufferSize;
    private Thread thread;
    private volatile boolean running, paused, failed;
    private volatile int peak;
    private long dataBytes;

    WavRecorder(File file, int sampleRate) throws IOException {
        int min = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) throw new IOException("Taxa de amostragem não suportada");
        bufferSize = Math.max(min, 8192);
        record = new AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize * 4);
        if (record.getState() != AudioRecord.STATE_INITIALIZED) {
            record.release();
            throw new IOException("Microfone indisponível");
        }
        try {
            out = new RandomAccessFile(file, "rw");
            out.setLength(0);
            out.write(WavHeader.build(sampleRate, 0));
        } catch (IOException e) {
            record.release();
            throw e;
        }
        this.sampleRate = sampleRate;
    }

    private final int sampleRate;

    void start() throws IOException {
        record.startRecording();
        if (record.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
            record.release();
            out.close();
            throw new IOException("Microfone em uso por outro app");
        }
        running = true;
        thread = new Thread(new Runnable() {
            @Override public void run() { loop(); }
        });
        thread.start();
    }

    private void loop() {
        byte[] buffer = new byte[bufferSize];
        try {
            while (running) {
                int n = record.read(buffer, 0, buffer.length);
                if (n < 0) { failed = true; return; }
                if (paused) continue;
                out.write(buffer, 0, n);
                dataBytes += n;
                int max = peak;
                for (int i = 0; i + 1 < n; i += 2) {
                    int sample = (short) ((buffer[i] & 0xff) | (buffer[i + 1] << 8));
                    max = Math.max(max, Math.abs(sample));
                }
                peak = max;
            }
        } catch (IOException e) {
            failed = true;
        }
    }

    void setPaused(boolean value) { paused = value; }

    boolean hasFailed() { return failed; }

    int takePeak() { int p = peak; peak = 0; return p; }

    /** Finaliza o arquivo. Retorna false se nada foi gravado. */
    boolean stop() {
        running = false;
        try { record.stop(); } catch (IllegalStateException ignored) { }
        try { thread.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        record.release();
        try {
            out.seek(0);
            out.write(WavHeader.build(sampleRate, dataBytes));
            out.close();
        } catch (IOException e) {
            return false;
        }
        return dataBytes > 0;
    }
}
