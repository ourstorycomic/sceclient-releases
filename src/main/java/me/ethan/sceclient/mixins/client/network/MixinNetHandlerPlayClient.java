package me.ethan.sceclient.mixins.client.network;

import me.ethan.sceclient.features.modules.PracticeModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S3EPacketTeams;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNetHandlerPlayClient {
    
    @Shadow
    private Minecraft gameController;

    @Inject(method = "addToSendQueue", at = @At("HEAD"), cancellable = true)
    private void onAddToSendQueue(Packet packetIn, CallbackInfo ci) {
        if (PracticeModule.INSTANCE != null && PracticeModule.INSTANCE.shouldBlockOutgoingPacket(packetIn)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleJoinGame", at = @At("TAIL"))
    private void onHandleJoinGame(S01PacketJoinGame packetIn, CallbackInfo ci) {
        if (PracticeModule.INSTANCE != null) {
            PracticeModule.INSTANCE.onServerTransitionPacket("S01PacketJoinGame");
        }
    }

    @Inject(method = "handleRespawn", at = @At("TAIL"))
    private void onHandleRespawn(S07PacketRespawn packetIn, CallbackInfo ci) {
        if (PracticeModule.INSTANCE != null) {
            PracticeModule.INSTANCE.onServerTransitionPacket("S07PacketRespawn");
        }
    }

    // --- FIX FOR 3FMC.COM VANILLA CRASH ---
    @Inject(method = "handleTeams", at = @At("HEAD"), cancellable = true)
    private void onHandleTeams(S3EPacketTeams packetIn, CallbackInfo ci) {
        if (this.gameController == null || this.gameController.theWorld == null) {
            ci.cancel();
        }
    }

    @Redirect(method = "handleTeams", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;getScoreboard()Lnet/minecraft/scoreboard/Scoreboard;"))
    private Scoreboard getScoreboardSafe(WorldClient world) {
        return world == null ? null : world.getScoreboard();
    }

    @Redirect(method = "handleTeams", at = @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/Scoreboard;getTeam(Ljava/lang/String;)Lnet/minecraft/scoreboard/ScorePlayerTeam;"))
    private ScorePlayerTeam getTeamSafe(Scoreboard scoreboard, String name) {
        return scoreboard == null ? null : scoreboard.getTeam(name);
    }

    @Redirect(method = "handleTeams", at = @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/Scoreboard;removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/scoreboard/ScorePlayerTeam;)V"))
    private void removePlayerFromTeamSafe(Scoreboard scoreboard, String playerName, ScorePlayerTeam team) {
        if (scoreboard == null || team == null || playerName == null) return;
        try {
            if (scoreboard.getPlayersTeam(playerName) == team) {
                scoreboard.removePlayerFromTeam(playerName, team);
            }
        } catch (IllegalStateException ignored) {
        }
    }

    @Inject(method = "handlePlayerPosLook", at = @At("HEAD"))
    private void onHandlePlayerPosLook(net.minecraft.network.play.server.S08PacketPlayerPosLook packetIn, CallbackInfo ci) {
        if (PracticeModule.INSTANCE != null) {
            PracticeModule.INSTANCE.onServerTeleport();
        }
    }
}
