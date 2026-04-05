package me.ethan.sceclient.mixins.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import me.ethan.sceclient.utils.SceClientDetector;
import me.ethan.sceclient.utils.KillTracker;
import me.ethan.sceclient.features.SettingsManager;

@Mixin(NetworkPlayerInfo.class)
public abstract class MixinNetworkPlayerInfo {

    @Shadow public abstract com.mojang.authlib.GameProfile getGameProfile();
    @Shadow public abstract ScorePlayerTeam getPlayerTeam();

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void onGetDisplayName(CallbackInfoReturnable<IChatComponent> cir) {
        boolean isDetected = SceClientDetector.INSTANCE.isDetected(this.getGameProfile().getId());
        boolean isSelf = Minecraft.getMinecraft().thePlayer != null && 
                         this.getGameProfile().getId().equals(Minecraft.getMinecraft().thePlayer.getUniqueID());

        if (isDetected || isSelf) {
            IChatComponent current = cir.getReturnValue();
            if (current == null) {
                current = new ChatComponentText(ScorePlayerTeam.formatPlayerName(this.getPlayerTeam(), this.getGameProfile().getName()));
            }
            if (SettingsManager.INSTANCE.showEloInTab.getBoolean()) {
                int elo = me.ethan.sceclient.utils.RoleManager.INSTANCE.getInfo(this.getGameProfile().getId()).elo;
                // Loại bỏ 3 khoảng trắng vì Logo được vẽ thủ công trong GuiPlayerTabOverlay
                // Việc thêm khoảng trắng vào IChatComponent làm hỏng prefix color detection của TeamHealthModule
                IChatComponent newComponent = current.createCopy();
                newComponent.appendSibling(new ChatComponentText(" \u00a7b[" + elo + " ELO]"));
                cir.setReturnValue(newComponent);
            }
        }
    }
}