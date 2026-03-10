package me.ethan.sceclient.utils;

import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C17PacketCustomPayload;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Detects other players who are also running SCE Client by exchanging UUIDs
 * over a custom plugin channel ("SCE|Detect").
 *
 * Flow:
 *   1. On join: broadcast our UUID on "SCE|Detect" (C17 → server → relay to others).
 *   2. On receiving S3F on "SCE|Detect": decode UUID and mark as detected.
 *   3. On world unload: clear detected set.
 *
 * Note: works only on servers/proxies that relay plugin channel messages
 * between players (some BungeeCord/Velocity servers do this for client mods).
 */
public class SceClientDetector {

    public static final SceClientDetector INSTANCE = new SceClientDetector();
    public static final String CHANNEL = "SCE|Detect";

    private final Set<UUID> detectedUsers = Collections.synchronizedSet(new HashSet<>());

    private SceClientDetector() {}

    public void markDetected(UUID uuid) {
        detectedUsers.add(uuid);
    }

    public boolean isDetected(UUID uuid) {
        return detectedUsers.contains(uuid);
    }

    public void clear() {
        detectedUsers.clear();
    }

    /**
     * Sends our UUID on the SCE detect channel so other SCE clients can recognise us.
     * Safe to call multiple times (idempotent as far as detection is concerned).
     */
    public void sendAnnounce(Minecraft mc) {
        if (mc.getNetHandler() == null || mc.thePlayer == null) return;
        UUID self = mc.thePlayer.getUniqueID();
        byte[] buf = new byte[16];
        ByteBuffer.wrap(buf)
                .putLong(self.getMostSignificantBits())
                .putLong(self.getLeastSignificantBits());
        try {
            mc.getNetHandler().addToSendQueue(
                    new C17PacketCustomPayload(CHANNEL,
                            new PacketBuffer(Unpooled.copiedBuffer(buf))));
        } catch (Exception ignored) {}
    }
}
