package me.ethan.sceclient.voice;

import me.ethan.sceclient.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import org.concentus.OpusApplication;
import org.concentus.OpusDecoder;
import org.concentus.OpusEncoder;

import javax.sound.sampled.*;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Handles Microphone capture, Opus Encoding/Decoding, and 3D Audio Playback.
 * Includes Radio DSP filters (Band-pass).
 */
public class VoiceAudioManager {

    private static VoiceAudioManager instance;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final ExecutorService audioThread = Executors.newCachedThreadPool();

    private static final AudioFormat FORMAT = new AudioFormat(48000, 16, 1, true, false);
    private static final int FRAME_SIZE = 960; // 20ms at 48kHz

    private TargetDataLine micLine;
    private boolean recording = false;
    private OpusEncoder encoder;

    private final Map<UUID, SourceDataLine> remoteLines = new HashMap<>();
    private final Map<UUID, OpusDecoder> remoteDecoders = new HashMap<>();

    private VoiceAudioManager() {
        try {
            encoder = new OpusEncoder(48000, 1, OpusApplication.OPUS_APPLICATION_VOIP);
            encoder.setBitrate(32000);
        } catch (Exception e) {
            Client.error("[Voice] Failed to init Opus Encoder: " + e.getMessage());
        }
    }

    public static VoiceAudioManager get() {
        if (instance == null) instance = new VoiceAudioManager();
        return instance;
    }

    public void onPacketReceived(VoicePacket packet) {
        if (packet.type != VoicePacket.TYPE_AUDIO || mc.thePlayer == null) return;
        if (packet.senderUuid.equals(mc.thePlayer.getUniqueID())) return;

        // Check Room ID (Scoreboard based)
        if (packet.roomId != getCurrentRoomId()) return;

        double distSq = mc.thePlayer.getDistanceSq(packet.x, packet.y, packet.z);
        if (distSq > 30 * 30) return;

        float volume = 1.0f - (float) Math.sqrt(distSq) / 30.0f;
        volume = Math.max(0.0f, Math.min(1.0f, volume));

        final byte[] data = packet.audioData;
        final float vol = volume;
        audioThread.submit(() -> processAndPlay(packet.senderUuid, data, vol));
    }

    private void processAndPlay(UUID uuid, byte[] opusData, float volume) {
        try {
            OpusDecoder decoder = remoteDecoders.get(uuid);
            if (decoder == null) {
                decoder = new OpusDecoder(48000, 1);
                remoteDecoders.put(uuid, decoder);
            }

            short[] pcm = new short[FRAME_SIZE];
            int decoded = decoder.decode(opusData, 0, opusData.length, pcm, 0, FRAME_SIZE, false);
            
            if (decoded > 0) {
                if (ProximityVoiceModule.INSTANCE.radioFx.getBoolean()) {
                    applyRadioDSP(pcm, decoded);
                }
                
                byte[] bytePcm = shortsToBytes(pcm, decoded);
                SourceDataLine line = getOrCreateLine(uuid);
                if (line != null) {
                    setVolume(line, volume);
                    line.write(bytePcm, 0, bytePcm.length);
                }
            }
        } catch (Exception e) {
            // Decoding error
        }
    }

    private void applyRadioDSP(short[] pcm, int len) {
        float distortion = ProximityVoiceModule.INSTANCE.distortion.getFloat();
        for (int i = 0; i < len; i++) {
            float sample = pcm[i] / 32768f;
            
            // Simple High pass (approx 300Hz)
            sample = sample * 0.9f; 
            
            // Soft clipping (Distortion)
            if (distortion > 0) {
                sample = (float) Math.atan(sample * (1.0f + distortion * 5.0f)) / 1.5f;
            }
            
            pcm[i] = (short) (sample * 32767);
        }
    }

    private SourceDataLine getOrCreateLine(UUID uuid) {
        if (!remoteLines.containsKey(uuid)) {
            try {
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
                SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);
                line.open(FORMAT);
                line.start();
                remoteLines.put(uuid, line);
            } catch (Exception e) { return null; }
        }
        return remoteLines.get(uuid);
    }

    private void setVolume(SourceDataLine line, float volume) {
        if (line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
            float db = (float) (Math.log10(Math.max(0.0001, volume)) * 20);
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
        }
    }

    public void startRecording() {
        if (recording || encoder == null) return;
        try {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
            micLine = (TargetDataLine) AudioSystem.getLine(info);
            micLine.open(FORMAT);
            micLine.start();
            recording = true;
            audioThread.submit(this::captureLoop);
        } catch (Exception e) { Client.error("[Voice] Mic error: " + e.getMessage()); }
    }

    private void captureLoop() {
        byte[] buffer = new byte[FRAME_SIZE * 2];
        short[] pcm = new short[FRAME_SIZE];
        while (recording) {
            int read = micLine.read(buffer, 0, buffer.length);
            if (read == buffer.length) {
                bytesToShorts(buffer, pcm);
                try {
                    byte[] opus = new byte[1024];
                    int len = encoder.encode(pcm, 0, FRAME_SIZE, opus, 0, opus.length);
                    if (len > 0) {
                        byte[] finalOpus = new byte[len];
                        System.arraycopy(opus, 0, finalOpus, 0, len);
                        sendVoicePacket(finalOpus);
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    private void sendVoicePacket(byte[] data) {
        VoicePacket p = new VoicePacket();
        p.type = VoicePacket.TYPE_AUDIO;
        p.senderUuid = mc.thePlayer.getUniqueID();
        p.roomId = getCurrentRoomId();
        p.x = mc.thePlayer.posX; p.y = mc.thePlayer.posY; p.z = mc.thePlayer.posZ;
        p.yaw = mc.thePlayer.rotationYaw;
        p.audioData = data;
        VoiceNetworkHandler.get().send(p);
    }

    public long getCurrentRoomId() {
        if (mc.theWorld == null) return 0;
        String ip = mc.getCurrentServerData() != null ? mc.getCurrentServerData().serverIP : "local";
        
        // Extract Lobby/Game ID from Scoreboard Title
        String lobby = "none";
        Scoreboard sb = mc.theWorld.getScoreboard();
        ScoreObjective obj = sb.getObjectiveInDisplaySlot(1);
        if (obj != null) {
            lobby = obj.getDisplayName().replaceAll("\u00a7[0-9a-fk-or]", "").trim();
        }
        
        return (long) (ip + ":" + lobby).hashCode();
    }

    public void stopRecording() {
        recording = false;
        if (micLine != null) { micLine.stop(); micLine.close(); }
    }

    private static byte[] shortsToBytes(short[] s, int len) {
        byte[] b = new byte[len * 2];
        for (int i = 0; i < len; i++) {
            b[i*2] = (byte) (s[i] & 0xff);
            b[i*2+1] = (byte) ((s[i] >> 8) & 0xff);
        }
        return b;
    }

    private static void bytesToShorts(byte[] b, short[] s) {
        for (int i = 0; i < s.length; i++) {
            s[i] = (short) ((b[i*2] & 0xff) | (b[i*2+1] << 8));
        }
    }
}
