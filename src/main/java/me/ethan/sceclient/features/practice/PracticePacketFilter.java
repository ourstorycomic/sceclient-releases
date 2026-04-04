package me.ethan.sceclient.features.practice;

import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C00PacketKeepAlive;
import net.minecraft.network.play.client.C0FPacketConfirmTransaction;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.C19PacketResourcePackStatus;

/**
 * Centralized outbound packet filtering for Practice Mode.
 */
public final class PracticePacketFilter {
    private static final String PLAY_CLIENT_PACKET_PREFIX = "net.minecraft.network.play.client.";

    private PracticePacketFilter() {
    }

    public static boolean shouldCancel(Packet packet) {
        if (packet == null) {
            return false;
        }

        // Keepalive + transaction + status packets are required to avoid
        // desync/timeout while still freezing all gameplay actions.
        if (packet instanceof C00PacketKeepAlive
            || packet instanceof C0FPacketConfirmTransaction
            || packet instanceof C16PacketClientStatus
            || packet instanceof C19PacketResourcePackStatus
            || packet instanceof net.minecraft.network.play.client.C17PacketCustomPayload) {
            return false;
        }

        return packet.getClass().getName().startsWith(PLAY_CLIENT_PACKET_PREFIX);
    }
}