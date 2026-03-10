package me.ethan.sceclient.mixins.client.network;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.InvMoveModule;
import me.ethan.sceclient.features.modules.NickHiderModule;
import me.ethan.sceclient.features.modules.TimeChangerModule;
import me.ethan.sceclient.database.SupabaseSync;
import me.ethan.sceclient.utils.SceClientDetector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.PacketThreadUtil;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S3FPacketCustomPayload;
import net.minecraft.util.ChatComponentText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNethandlerPlayClient {

    @Shadow private Minecraft gameController;

    /** Announce ourselves as an SCE user when we join the game. */
    @Inject(method = "handleJoinGame", at = @At("TAIL"), remap = false)
    private void onJoinGame(S01PacketJoinGame packetIn, CallbackInfo ci) {
        SceClientDetector.INSTANCE.clear();
        // Clear cached remote cosmetics so players in the new world are re-fetched.
        // This re-triggers markDetected() and restores SCE badges in nametags/tab list.
        me.ethan.sceclient.cosmetics.CosmeticManager.INSTANCE.onWorldJoin();
        // Reset TeamHealth game flag — must wait for the game-start chat message again.
        // This prevents TeamHealth from showing in lobby after a same-server game→lobby
        // transition (S01 fires but theWorld never becomes null on BungeeCord servers).
        me.ethan.sceclient.features.modules.TeamHealthModule.inGame = false;
        SceClientDetector.INSTANCE.sendAnnounce(this.gameController);
        // Register this player in Supabase so other SCE-Client users can
        // detect them, see their badge, and fetch their cosmetics.
        // thePlayer may not be fully spawned yet at JOIN time,
        // so we do this on a slight delay via a daemon thread.
        new Thread(() -> {
            try { Thread.sleep(2000); } catch (InterruptedException ignored) {}
            net.minecraft.client.entity.EntityPlayerSP p = this.gameController.thePlayer;
            if (p != null) {
                // Mark ourselves as detected so our own badge appears in our tab list
                SceClientDetector.INSTANCE.markDetected(p.getUniqueID());
                String uuid = p.getUniqueID().toString();
                String name = p.getName();
                // 1. Create row if first time (insertIgnore = won't overwrite)
                SupabaseSync.registerPlayer(uuid, name);
                // 2. Wait a moment for the insert to complete, then push the ACTUAL
                //    cosmetics so the row reflects current selections, not the "None"
                //    defaults from registerPlayer. This also re-syncs cosmetics after
                //    a server transition where the WS broadcast may have been missed.
                try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
                me.ethan.sceclient.cosmetics.CosmeticManager cm
                        = me.ethan.sceclient.cosmetics.CosmeticManager.INSTANCE;
                SupabaseSync.pushCosmetics(
                        uuid, name,
                        cm.selectedCloth    != null ? cm.selectedCloth.name    : "None",
                        cm.selectedVest     != null ? cm.selectedVest.name     : "None",
                        cm.selectedMask     != null ? cm.selectedMask.name     : "None",
                        cm.selectedBackpack != null ? cm.selectedBackpack.name : "None"
                );
            }
        }, "SCE-Register").start();
    }

    /**
     * Intercept incoming custom payload packets.
     * If on our SCE detect channel, decode the sender's UUID and mark them.
     * Cancel so vanilla doesn't log an "unknown channel" warning.
     */
    @Inject(method = "handleCustomPayload", at = @At("HEAD"), cancellable = true, remap = false)
    private void onCustomPayload(S3FPacketCustomPayload packetIn, CallbackInfo ci) {
        if (!SceClientDetector.CHANNEL.equals(packetIn.getChannelName())) return;
        PacketBuffer buf = packetIn.getBufferData();
        if (buf != null && buf.readableBytes() >= 16) {
            long msb = buf.getLong(buf.readerIndex());
            long lsb = buf.getLong(buf.readerIndex() + 8);
            UUID uuid = new UUID(msb, lsb);
            // Don't mark ourselves
            if (this.gameController.thePlayer == null
                    || !uuid.equals(this.gameController.thePlayer.getUniqueID())) {
                SceClientDetector.INSTANCE.markDetected(uuid);
                // Re-announce so the newly detected player also notices us
                SceClientDetector.INSTANCE.sendAnnounce(this.gameController);
            }
        }
        ci.cancel();
    }

    /**
     * InvMove snap-back fix.
     *
     * Root cause: Multiplayer servers (e.g. Hypixel) respond to inventory
     * clicks / movement with S08PacketPlayerPosLook to confirm/correct position.
     * Vanilla applies setPositionAndRotation() which snaps the player AND also
     * sends a C06 confirmation with the new position.
     *
     * Previous approach (ci.cancel) skipped the C06 confirmation entirely,
     * which caused Hypixel to either disconnect the client or keep resending
     * corrections, making inventory operations fail.
     *
     * New approach (@Redirect on setPositionAndRotation):
     *   - The C06 confirmation is still sent (uses current player posX/Y/Z
     *     since we didn't snap, the server sees our actual walking position).
     *   - Only the position snap is suppressed; rotation is still synced.
     *   - Corrections > 10 blocks (real teleport / respawn) are still applied.
     */
    @Redirect(
        method = "handlePlayerPosLook",
        at = @At(value = "INVOKE",
                 target = "Lnet/minecraft/entity/player/EntityPlayer;setPositionAndRotation(DDDFF)V"),
        remap = false
    )
    private void invMoveAbsorbPosCorrection(EntityPlayer player,
                                             double x, double y, double z,
                                             float yaw, float pitch) {
        if (!isInvMoveScreen(this.gameController)) {
            player.setPositionAndRotation(x, y, z, yaw, pitch);
            return;
        }

        double dx = x - player.posX;
        double dy = y - player.posY;
        double dz = z - player.posZ;
        if (dx * dx + dy * dy + dz * dz > 100.0) {
            // Real teleport (> 10 blocks: respawn, /tp, warp) — apply normally.
            player.setPositionAndRotation(x, y, z, yaw, pitch);
            return;
        }

        // Small anti-cheat correction: absorb position snap, keep only rotation sync.
        // The C06 confirmation below still fires (using current posX/Y/Z), so the
        // server sees our actual walking position and won't disconnect us.
        player.rotationYaw   = yaw;
        player.rotationPitch = pitch;
        player.prevRotationYaw   = yaw;
        player.prevRotationPitch = pitch;
    }

    /**
     * Tracks the last time InvMove was actively open.
     * Used to extend correction absorption after inventory close.
     */
    private static volatile long lastInvMoveActiveMs = 0L;

    /**
     * True when InvMove is active, OR within 700ms of closing.
     *
     * The grace period covers the round-trip time for a server correction:
     * at 300ms ping the server's S08 correction arrives up to ~600ms after
     * the inventory closes.  Without the grace period the correction is applied
     * (screen already null) and the player snaps back.
     */
    private static boolean isInvMoveScreen(Minecraft mc) {
        if (InvMoveModule.INSTANCE == null
                || !ModuleConfig.INSTANCE.isEnabled(InvMoveModule.INSTANCE)) return false;
        GuiScreen s = mc.currentScreen;
        if (s instanceof GuiChat) return false;
        if (s != null) {
            lastInvMoveActiveMs = System.currentTimeMillis();
            return true;
        }
        // Grace period: keep absorbing corrections for 700 ms after close
        return (System.currentTimeMillis() - lastInvMoveActiveMs) < 700L;
    }

    @Inject(method = "handleTimeUpdate", at = @At("HEAD"), cancellable = true)
    private void handleTimeUpdate(S03PacketTimeUpdate packetIn, CallbackInfo ci) {
        if (ModuleConfig.INSTANCE.isEnabled(TimeChangerModule.INSTANCE)) {
            long timeOffset = 0;
            // 0=Vanilla, 1=Day, 2=Sunset, 3=Night
            switch (TimeChangerModule.INSTANCE.time.getInt()) {
                case 1: timeOffset = -6000L; break;
                case 2: timeOffset = -22880L; break;
                case 3: timeOffset = -18000L; break;
            }
            
            if (timeOffset != 0) {
                // S03PacketTimeUpdate(totalWorldTime, worldTime, doDayLightCycle)
                // Fix: Pass totalWorldTime as 1st arg, and our custom time as 2nd arg
                S03PacketTimeUpdate packet = new S03PacketTimeUpdate(packetIn.getTotalWorldTime(), timeOffset, true);
                
                PacketThreadUtil.checkThreadAndEnqueue((Packet<INetHandlerPlayClient>) packet, (INetHandlerPlayClient) (Object) this, this.gameController);
                this.gameController.theWorld.setTotalWorldTime(packetIn.getTotalWorldTime());
                this.gameController.theWorld.setWorldTime(packetIn.getWorldTime());
                ci.cancel();
            }
        }
    }

    /**
     * NickHider: visually replace our real username with the fake nick in chat messages.
     * This is purely client-side — the server still sees and logs our real name.
     */
    @Inject(method = "handleChat", at = @At("HEAD"), cancellable = true, remap = false)
    private void onHandleChat(S02PacketChat packetIn, CallbackInfo ci) {
        if (NickHiderModule.INSTANCE == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(NickHiderModule.INSTANCE)) return;
        if (this.gameController.thePlayer == null) return;
        String realName = this.gameController.thePlayer.getName();
        String nick = NickHiderModule.INSTANCE.nick.getObject().toString();
        if (packetIn.getType() == 2) return; // action bar — don't touch
        String raw = packetIn.getChatComponent().getFormattedText();
        if (raw.contains(realName)) {
            this.gameController.ingameGUI.getChatGUI()
                    .printChatMessage(new ChatComponentText(raw.replace(realName, nick)));
            ci.cancel();
        }
    }
}