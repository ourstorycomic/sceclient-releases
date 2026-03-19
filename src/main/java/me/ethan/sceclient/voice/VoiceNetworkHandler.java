package me.ethan.sceclient.voice;

import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.DatagramPacket;
import io.netty.channel.socket.nio.NioDatagramChannel;
import me.ethan.sceclient.Client;
import java.net.InetSocketAddress;

/**
 * Netty UDP Client for S.C.E Voice Chat.
 * Handles connecting to the relay server and transmitting voice packets.
 */
public class VoiceNetworkHandler extends SimpleChannelInboundHandler<DatagramPacket> {

    private static VoiceNetworkHandler instance;
    private EventLoopGroup group;
    private Channel channel;
    private InetSocketAddress serverAddress;
    
    private boolean connected = false;

    private VoiceNetworkHandler() {}

    public static VoiceNetworkHandler get() {
        if (instance == null) instance = new VoiceNetworkHandler();
        return instance;
    }

    public void connect(String host, int port) {
        if (connected) return;

        this.serverAddress = new InetSocketAddress(host, port);
        this.group = new NioEventLoopGroup(1); // Single thread is enough for audio UDP
        
        try {
            Bootstrap b = new Bootstrap();
            b.group(group)
             .channel(NioDatagramChannel.class)
             .handler(this);

            this.channel = b.bind(0).sync().channel();
            this.connected = true;
            Client.info("[Voice] Connected to relay at " + host + ":" + port);
        } catch (Exception e) {
            Client.error("[Voice] Failed to start UDP client: " + e.getMessage());
            shutdown();
        }
    }

    public void send(VoicePacket packet) {
        if (channel == null || !connected) return;

        ByteBuf buf = channel.alloc().buffer(256);
        packet.write(buf);
        
        channel.writeAndFlush(new DatagramPacket(buf, serverAddress));
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, DatagramPacket msg) {
        ByteBuf buf = msg.content();
        VoicePacket packet = new VoicePacket();
        try {
            packet.read(buf);
            // Pass to AudioManager for decoding and spatial playback
            VoiceAudioManager.get().onPacketReceived(packet);
        } catch (Exception e) {
            // Malformed packet
        }
    }

    public void shutdown() {
        connected = false;
        if (channel != null) {
            channel.close();
        }
        if (group != null) {
            group.shutdownGracefully();
        }
        Client.info("[Voice] Network shut down.");
    }

    public boolean isConnected() {
        return connected;
    }
}
