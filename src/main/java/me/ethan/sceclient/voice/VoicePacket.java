package me.ethan.sceclient.voice;

import io.netty.buffer.ByteBuf;
import java.util.UUID;

/**
 * Binary UDP packet for SCE Client Voice Chat.
 * Designed for low-latency transmission of Opus audio + 3D position data.
 */
public class VoicePacket {

    public static final byte TYPE_HANDSHAKE = 1;
    public static final byte TYPE_AUDIO     = 2;
    public static final byte TYPE_PING      = 3;

    public byte type;
    public long sequence;
    public UUID senderUuid;
    public long roomId;
    public double x, y, z;
    public float yaw;
    public byte[] audioData;

    public VoicePacket() {}

    /** Serializes this packet into a ByteBuf for UDP transmission. */
    public void write(ByteBuf buf) {
        buf.writeByte(type);
        buf.writeLong(sequence);
        buf.writeLong(senderUuid.getMostSignificantBits());
        buf.writeLong(senderUuid.getLeastSignificantBits());
        buf.writeLong(roomId);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(yaw);
        
        if (audioData != null) {
            buf.writeInt(audioData.length);
            buf.writeBytes(audioData);
        } else {
            buf.writeInt(0);
        }
    }

    /** Deserializes a packet from an incoming ByteBuf. */
    public void read(ByteBuf buf) {
        this.type       = buf.readByte();
        this.sequence   = buf.readLong();
        this.senderUuid = new UUID(buf.readLong(), buf.readLong());
        this.roomId     = buf.readLong();
        this.x          = buf.readDouble();
        this.y          = buf.readDouble();
        this.z          = buf.readDouble();
        this.yaw        = buf.readFloat();
        
        int len = buf.readInt();
        if (len > 0 && len < 4096) { // Safety cap
            this.audioData = new byte[len];
            buf.readBytes(this.audioData);
        }
    }
}
