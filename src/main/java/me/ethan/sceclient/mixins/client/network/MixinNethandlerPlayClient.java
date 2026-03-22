package me.ethan.sceclient.mixins.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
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
public abstract class MixinNethandlerPlayClient {

    @Shadow
    private Minecraft gameController;

    @Inject(method = "handleTeams", at = @At("HEAD"), cancellable = true)
    private void onHandleTeams(S3EPacketTeams packetIn, CallbackInfo ci) {
        // Log to terminal so we know the mixin is actually active
        if (this.gameController == null || this.gameController.theWorld == null) {
            System.out.println("[SCE-DEBUG] handleTeams blocked (World is NULL)");
            ci.cancel();
        }
    }

    @Redirect(method = "handleTeams", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;getScoreboard()Lnet/minecraft/scoreboard/Scoreboard;"))
    private Scoreboard getScoreboardSafe(WorldClient world) {
        if (world == null) {
            System.out.println("[SCE-DEBUG] getScoreboard redirected (World is NULL)");
            return null;
        }
        return world.getScoreboard();
    }

    @Redirect(method = "handleTeams", at = @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/Scoreboard;getTeam(Ljava/lang/String;)Lnet/minecraft/scoreboard/ScorePlayerTeam;"))
    private ScorePlayerTeam getTeamSafe(Scoreboard scoreboard, String name) {
        if (scoreboard == null) {
            // If the world died mid-method, return null for the team to prevent NPE
            return null;
        }
        return scoreboard.getTeam(name);
    }

    @Redirect(method = "handleTeams", at = @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/Scoreboard;removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/scoreboard/ScorePlayerTeam;)V"))
    private void removePlayerFromTeamSafe(Scoreboard scoreboard, String playerName, ScorePlayerTeam team) {
        if (scoreboard == null || team == null || playerName == null) return;
        
        // Defensive check against vanilla throwing IllegalStateException
        try {
            if (scoreboard.getPlayersTeam(playerName) == team) {
                scoreboard.removePlayerFromTeam(playerName, team);
            }
        } catch (IllegalStateException e) {
            System.err.println("[SCE-ERROR] Failed to remove player '" + playerName + "' from team '" + team.getRegisteredName() + "': " + e.getMessage());
        }
    }
}