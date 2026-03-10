package me.ethan.sceclient.mixins.client.gui;

import com.google.common.collect.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.*;
import net.minecraft.scoreboard.*;
import net.minecraft.util.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import me.ethan.sceclient.*;
import me.ethan.sceclient.config.*;
import me.ethan.sceclient.features.modules.*;

import java.util.*;

@Mixin(GuiIngame.class)
public class MixinGuiIngame extends Gui {
    @Shadow
    @Final
    private Minecraft mc;

    @Inject(method = "renderGameOverlay", at = @At("RETURN"))
    private void renderGameOverlay(float partialTicks, CallbackInfo ci) {
        Client.INSTANCE.onRenderOverlay();
    }

    @Inject(method = "renderGameOverlay", at = @At("RETURN"))
    private void renderInventoryViewer(float partialTicks, CallbackInfo ci) {
        if (PlayerInventoryViewerModule.INSTANCE == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(PlayerInventoryViewerModule.INSTANCE)) return;
        PlayerInventoryViewerModule.INSTANCE.onRenderOverlay(new ScaledResolution(this.mc));
    }

    @Inject(method = "renderGameOverlay", at = @At("RETURN"))
    private void renderHealthIndicator(float partialTicks, CallbackInfo ci) {
        if (HealthIndicatorModule.INSTANCE == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(HealthIndicatorModule.INSTANCE)) return;
        HealthIndicatorModule.INSTANCE.onRenderOverlay(new ScaledResolution(this.mc));
    }

    @Inject(method = "renderGameOverlay", at = @At("RETURN"))
    private void onNightVision(float partialTicks, CallbackInfo ci) {
        if (NightVisionModule.INSTANCE == null) return;
        NightVisionModule.INSTANCE.onRenderOverlay(partialTicks);
    }

    @Inject(method = "renderGameOverlay", at = @At("RETURN"))
    private void renderWeaponWheel(float partialTicks, CallbackInfo ci) {
        if (WeaponWheelModule.INSTANCE == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(WeaponWheelModule.INSTANCE)) return;
        WeaponWheelModule.INSTANCE.onRenderOverlay(new ScaledResolution(this.mc));
    }

    @Inject(method = "renderGameOverlay", at = @At("RETURN"))
    private void renderHitDirection(float partialTicks, CallbackInfo ci) {
        if (HitDirectionModule.INSTANCE == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(HitDirectionModule.INSTANCE)) return;
        HitDirectionModule.INSTANCE.onRenderOverlay(partialTicks);
    }

    // NOTE: ItemHighlightModule now extends IModuleRenderer and is rendered
    // automatically by Client.onRenderOverlay() along with all other HUD modules.

    @Redirect(method = "renderGameOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiIngame;showCrosshair()Z"))
    private boolean showCrosshair(GuiIngame guiIngame) {
        if (this.mc.gameSettings.showDebugInfo && !this.mc.thePlayer.hasReducedDebug() && !this.mc.gameSettings.reducedDebugInfo) {
            return false;
        }
        if (!this.mc.playerController.isSpectator()) {
            return CrosshairModule.INSTANCE.showInThird.getBoolean() || this.mc.gameSettings.thirdPersonView == 0;
        }
        if (this.mc.pointedEntity != null) {
            return true;
        }
        if (this.mc.objectMouseOver != null && this.mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            final BlockPos blockpos = this.mc.objectMouseOver.getBlockPos();
            return this.mc.theWorld.getTileEntity(blockpos) instanceof IInventory;
        }
        return false;
    }

    @Redirect(method = "renderGameOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiIngame;drawTexturedModalRect(IIIIII)V"))
    private void renderCrosshair(GuiIngame guiIngame, int x, int y, int textureX, int textureY, int width, int height) {
        if (ModuleConfig.INSTANCE.isEnabled(CrosshairModule.INSTANCE)) {
            final ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
            CrosshairModule.INSTANCE.render(guiIngame, sr.getScaledWidth() / 2, sr.getScaledHeight() / 2, x, y);
        } else {
            guiIngame.drawTexturedModalRect(x, y, textureX, textureY, width, height);
        }
    }

    /**
     * Full scoreboard sidebar renderer with ScoreboardModule support.
     * Handles: hideSidebar, hideBackground, hideNumbers, backgroundColor, scale.
     *
     * @author ethan
     */
    @Overwrite
    protected void renderScoreboard(ScoreObjective objective, ScaledResolution scaledRes) {
        ScoreboardModule mod = ScoreboardModule.INSTANCE;
        boolean custom       = mod != null && ModuleConfig.INSTANCE.isEnabled(mod);

        if (custom && mod.hideSidebar.getBoolean()) return;

        Scoreboard scoreboard = objective.getScoreboard();
        Collection<Score> allScores = scoreboard.getSortedScores(objective);
        List<Score> list = Lists.newArrayList(Iterables.filter(allScores,
                (Score s) -> s.getPlayerName() != null && !s.getPlayerName().startsWith("#")));

        Collection<Score> collection = list.size() > 15
                ? Lists.newArrayList(Iterables.skip(list, list.size() - 15))
                : list;

        int maxWidth = this.mc.fontRendererObj.getStringWidth(objective.getDisplayName());
        for (Score score : collection) {
            ScorePlayerTeam team = scoreboard.getPlayersTeam(score.getPlayerName());
            String name = ScorePlayerTeam.formatPlayerName(team, score.getPlayerName());
            maxWidth = Math.max(maxWidth,
                    this.mc.fontRendererObj.getStringWidth(name + ": " + score.getScorePoints()));
        }

        int fontH  = this.mc.fontRendererObj.FONT_HEIGHT;
        int totalH = collection.size() * fontH;
        int pad    = 3;

        // Vanilla positions (used as base for the position translate).
        int vanillaRightX = scaledRes.getScaledWidth() - pad + 2;
        int vanillaBaseY  = scaledRes.getScaledHeight() / 2 + totalH / 3;
        int leftX  = scaledRes.getScaledWidth() - maxWidth - pad;
        int rightX = vanillaRightX;
        int baseY  = vanillaBaseY;

        int bgColor  = custom ? mod.backgroundColor.getColor() : 0x50000000;
        int bgTitle  = custom ? (mod.backgroundColor.getColor() | 0xFF000000) : 0x60000000;
        float scale  = (custom && mod.scale != null) ? mod.scale.getFloat() : 1.0f;
        boolean hideBg  = custom && mod.hideBackground.getBoolean();
        boolean hideNum = custom && mod.hideNumbers.getBoolean();

        // One matrix for both position translate and scale.
        GlStateManager.pushMatrix();
        if (custom) {
            float txX = (float) ModuleConfig.INSTANCE.getActualX(mod) - vanillaRightX;
            float txY = (float) ModuleConfig.INSTANCE.getActualY(mod) - vanillaBaseY;
            GlStateManager.translate(txX, txY, 0);
        }
        if (scale != 1.0f) {
            int sw = scaledRes.getScaledWidth(), sh = scaledRes.getScaledHeight();
            GlStateManager.translate(sw, sh, 0);
            GlStateManager.scale(scale, scale, 1);
            GlStateManager.translate(-sw, -sh, 0);
        }

        int i = 0;
        for (Score score : collection) {
            ++i;
            ScorePlayerTeam team = scoreboard.getPlayersTeam(score.getPlayerName());
            String name  = ScorePlayerTeam.formatPlayerName(team, score.getPlayerName());
            String pts   = EnumChatFormatting.RED + "" + score.getScorePoints();
            int rowY = baseY - i * fontH + pad;

            if (!hideBg) drawRect(leftX - 2, rowY, rightX, rowY + fontH, bgColor);
            this.mc.fontRendererObj.drawString(name, leftX, rowY, 553648127);
            if (!hideNum) this.mc.fontRendererObj.drawString(pts,
                    rightX - this.mc.fontRendererObj.getStringWidth(pts), rowY, 16777215);

            if (i == collection.size()) {
                String title = objective.getDisplayName();
                if (!hideBg) {
                    drawRect(leftX - 2, rowY - fontH - 1, rightX, rowY - 1, bgTitle);
                    drawRect(leftX - 2, rowY - 1,          rightX, rowY,    bgColor);
                }
                this.mc.fontRendererObj.drawString(title,
                        leftX + maxWidth / 2 - this.mc.fontRendererObj.getStringWidth(title) / 2,
                        rowY - fontH, 16777215);
            }
        }

        GlStateManager.popMatrix();
    }

    /**
     * When holding a bow, draws §7Arrows: §eN above the item-name tooltip area
     * (centred at the bottom of the screen).
     */
    @Inject(method = "renderGameOverlay", at = @At("RETURN"))
    private void renderBowArrowCount(float partialTicks, CallbackInfo ci) {
        if (this.mc.thePlayer == null) return;
        ItemStack held = this.mc.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBow)) return;
        int arrowCount = 0;
        for (int i = 0; i < this.mc.thePlayer.inventory.getSizeInventory(); i++) {
            ItemStack stack = this.mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == Items.arrow) {
                arrowCount += stack.stackSize;
            }
        }
        ScaledResolution sr = new ScaledResolution(this.mc);
        int sw = sr.getScaledWidth();
        int sh = sr.getScaledHeight();
        String text = "\u00a77Arrows: \u00a7e" + arrowCount;
        int fontH = this.mc.fontRendererObj.FONT_HEIGHT;
        this.mc.fontRendererObj.drawStringWithShadow(text,
                (float)((sw - this.mc.fontRendererObj.getStringWidth(text)) / 2),
                sh - 59 + fontH + 2, 0xFFFFFF);
    }
}
