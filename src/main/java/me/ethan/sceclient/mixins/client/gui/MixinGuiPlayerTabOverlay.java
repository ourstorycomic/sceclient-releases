package me.ethan.sceclient.mixins.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.utils.SceClientDetector;

@Mixin(GuiPlayerTabOverlay.class)
public abstract class MixinGuiPlayerTabOverlay extends Gui {
    @Inject(method = "renderPlayerlist", at = @At("HEAD"))
    private void onRenderPlayerlistHead(int width, net.minecraft.scoreboard.Scoreboard scoreboardIn, net.minecraft.scoreboard.ScoreObjective scoreObjectiveIn, CallbackInfo ci) {
        Client.ignoreCustomFont = true;
    }

    @Inject(method = "renderPlayerlist", at = @At("RETURN"))
    private void onRenderPlayerlistReturn(int width, net.minecraft.scoreboard.Scoreboard scoreboardIn, net.minecraft.scoreboard.ScoreObjective scoreObjectiveIn, CallbackInfo ci) {
        Client.ignoreCustomFont = false;
    }
}