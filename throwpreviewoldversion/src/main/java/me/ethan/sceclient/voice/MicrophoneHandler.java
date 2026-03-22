package me.ethan.sceclient.voice;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class MicrophoneHandler {
    private static final AudioFormat FORMAT = new AudioFormat(16000, 16, 1, true, false);
    private TargetDataLine line;

    public MicrophoneHandler() {
        try {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
            line = (TargetDataLine) AudioSystem.getLine(info);
            line.open(FORMAT);
            line.start();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public boolean checkForWakeWord() {
        // Simple energy detection as a stub for wake-word
        if (line == null) return false;
        byte[] buffer = new byte[1024];
        int available = line.available();
        if (available < buffer.length) return false;
        
        line.read(buffer, 0, buffer.length);
        long sum = 0;
        for (int i = 0; i < buffer.length; i += 2) {
            short sample = (short) ((buffer[i] & 0xff) | (buffer[i + 1] << 8));
            sum += Math.abs(sample);
        }
        double avg = sum / (buffer.length / 2.0);
        return avg > 5000; // Threshold for "wake word" (loud noise)
    }

    public byte[] captureAudio(int durationMs) {
        if (line == null) return new byte[0];
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int bytesToRead = (int) (FORMAT.getFrameRate() * FORMAT.getFrameSize() * (durationMs / 1000.0));
        byte[] buffer = new byte[4096];
        int totalRead = 0;
        
        while (totalRead < bytesToRead) {
            int toRead = Math.min(buffer.length, bytesToRead - totalRead);
            int read = line.read(buffer, 0, toRead);
            if (read == -1) break;
            out.write(buffer, 0, read);
            totalRead += read;
        }
        return out.toByteArray();
    }

    public byte[] addWavHeader(byte[] pcm) {
        int totalDataLen = pcm.length + 36;
        int bitrate = (int) (FORMAT.getSampleRate() * FORMAT.getSampleSizeInBits() * FORMAT.getChannels() / 8);
        
        ByteBuffer buffer = ByteBuffer.allocate(44 + pcm.length);
        buffer.order(ByteOrder.LITTLE_ENDIAN);
        
        buffer.put("RIFF".getBytes());
        buffer.putInt(totalDataLen);
        buffer.put("WAVE".getBytes());
        buffer.put("fmt ".getBytes());
        buffer.putInt(16);
        buffer.putShort((short) 1);
        buffer.putShort((short) FORMAT.getChannels());
        buffer.putInt((int) FORMAT.getSampleRate());
        buffer.putInt(bitrate);
        buffer.putShort((short) (FORMAT.getChannels() * FORMAT.getSampleSizeInBits() / 8));
        buffer.putShort((short) FORMAT.getSampleSizeInBits());
        buffer.put("data".getBytes());
        buffer.putInt(pcm.length);
        buffer.put(pcm);
        
        return buffer.array();
    }

    public void flush() {
        if (line != null) line.flush();
    }
}
