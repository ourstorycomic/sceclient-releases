package me.ethan.sceclient.voice;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import net.minecraft.client.Minecraft;

public class MicrophoneHandler {
    private TargetDataLine line;
    private final AudioFormat format;

    public MicrophoneHandler() {
        format = new AudioFormat(16000, 16, 1, true, false);
        try {
            // Debug: Log available input devices to console
            Mixer.Info[] mixerInfos = AudioSystem.getMixerInfo();
            for (Mixer.Info info : mixerInfos) {
                Mixer m = AudioSystem.getMixer(info);
                if (m.isLineSupported(new DataLine.Info(TargetDataLine.class, format))) {
                    me.ethan.sceclient.Client.info("MicrophoneHandler: Found input device: " + info.getName() + " (" + info.getDescription() + ")");
                }
            }
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
            line = (TargetDataLine) AudioSystem.getLine(info);
            me.ethan.sceclient.Client.info("MicrophoneHandler: Opened default line: " + line.getLineInfo());
            line.open(format);
            line.start();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * run continuous wake word detection using lightweight library (pseudo)
     */
    public boolean checkForWakeWord() {
        // log status each call for debugging
        boolean enabled = me.ethan.sceclient.config.ModuleConfig.INSTANCE.isEnabled(me.ethan.sceclient.features.modules.VoiceModule.INSTANCE);
        me.ethan.sceclient.Client.debug("checkForWakeWord called (module enabled={})", enabled);
        // if user has disabled the voice assistant module, skip entirely
        if (!enabled) {
            if (Minecraft.getMinecraft().thePlayer != null) {
                Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("[Voice] module disabled"));
            }
            return false;
        }
        // only trigger on the configured keybind; remove all automatic VAD
        try {
            boolean keyTriggered = false;
            if (me.ethan.sceclient.features.modules.VoiceModule.INSTANCE != null) {
                Object obj = me.ethan.sceclient.features.modules.VoiceModule.INSTANCE.keybind.getObject();
                if (obj instanceof me.ethan.sceclient.utils.KeyBinding) {
                    int code = ((me.ethan.sceclient.utils.KeyBinding) obj).getKeyCode();
                    me.ethan.sceclient.Client.debug("Wake-key code {} checked", code);
                    if (org.lwjgl.input.Keyboard.isKeyDown(code)) {
                        keyTriggered = true;
                    }
                }
            }

            if (keyTriggered) {
                me.ethan.sceclient.Client.debug("wake key pressed");
                if (Minecraft.getMinecraft().thePlayer != null) {
                    // sound feedback only
                    Minecraft.getMinecraft().thePlayer.playSound("random.orb", 1.0f, 1.0f);
                }
                return true;
            }
        } catch (Throwable ignored) {
        }

        // no audio-based detection
        return false;
    }

    private double calculateRMS(byte[] buffer, int length) {
        long sum = 0;
        for (int i = 0; i < length; i += 2) {
            // Convert 2 bytes to 16-bit int (Little Endian)
            int sample = (buffer[i] & 0xFF) | (buffer[i + 1] << 8);
            if (sample > 32767) sample -= 65536; // sign extension
            sum += sample * sample;
        }
        return Math.sqrt(sum / (length / 2.0));
    }

    /**
     * capture specified milliseconds of audio
     */
    public byte[] captureAudio(int millis) {
        int bytesToRead = (int) (format.getFrameSize() * format.getFrameRate() * millis / 1000);
        byte[] data = new byte[bytesToRead];
        int read = 0;
        while (read < bytesToRead) {
            int n = line.read(data, read, bytesToRead - read);
            if (n < 0) break;
            read += n;
        }
        return data;
    }

    public void flush() {
        if (line != null) {
            line.flush();
        }
    }

    public byte[] addWavHeader(byte[] pcmData) {
        int totalDataLen = pcmData.length + 36;
        long sampleRate = (long) format.getSampleRate();
        int channels = format.getChannels();
        long byteRate = (long) (format.getSampleRate() * format.getChannels() * format.getSampleSizeInBits() / 8);
        
        byte[] header = new byte[44];
        
        header[0] = 'R'; header[1] = 'I'; header[2] = 'F'; header[3] = 'F';
        header[4] = (byte) (totalDataLen & 0xff);
        header[5] = (byte) ((totalDataLen >> 8) & 0xff);
        header[6] = (byte) ((totalDataLen >> 16) & 0xff);
        header[7] = (byte) ((totalDataLen >> 24) & 0xff);
        header[8] = 'W'; header[9] = 'A'; header[10] = 'V'; header[11] = 'E';
        header[12] = 'f'; header[13] = 'm'; header[14] = 't'; header[15] = ' ';
        header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0;
        header[20] = 1; header[21] = 0;
        header[22] = (byte) channels; header[23] = 0;
        header[24] = (byte) (sampleRate & 0xff);
        header[25] = (byte) ((sampleRate >> 8) & 0xff);
        header[26] = (byte) ((sampleRate >> 16) & 0xff);
        header[27] = (byte) ((sampleRate >> 24) & 0xff);
        header[28] = (byte) (byteRate & 0xff);
        header[29] = (byte) ((byteRate >> 8) & 0xff);
        header[30] = (byte) ((byteRate >> 16) & 0xff);
        header[31] = (byte) ((byteRate >> 24) & 0xff);
        header[32] = (byte) (channels * 16 / 8); header[33] = 0;
        header[34] = 16; header[35] = 0;
        header[36] = 'd'; header[37] = 'a'; header[38] = 't'; header[39] = 'a';
        header[40] = (byte) (pcmData.length & 0xff);
        header[41] = (byte) ((pcmData.length >> 8) & 0xff);
        header[42] = (byte) ((pcmData.length >> 16) & 0xff);
        header[43] = (byte) ((pcmData.length >> 24) & 0xff);

        byte[] wav = new byte[header.length + pcmData.length];
        System.arraycopy(header, 0, wav, 0, header.length);
        System.arraycopy(pcmData, 0, wav, header.length, pcmData.length);
        return wav;
    }
}
