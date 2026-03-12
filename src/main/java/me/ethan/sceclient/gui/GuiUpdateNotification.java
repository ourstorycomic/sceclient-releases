package me.ethan.sceclient.gui;

import me.ethan.sceclient.Client;
import me.ethan.sceclient.updater.*;
import me.ethan.sceclient.gui.utils.GuiUtils;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import java.io.IOException;

/**
 * GUI thông báo update mới
 */
public class GuiUpdateNotification extends net.minecraft.client.gui.GuiScreen {
    private final net.minecraft.client.gui.GuiScreen parent;
    private final UpdateChecker checker;
    private UpdateDownloader downloader;
    private boolean downloading = false;
    private boolean downloadComplete = false; // true when file fully downloaded
    
    public GuiUpdateNotification(net.minecraft.client.gui.GuiScreen parent, UpdateChecker checker) {
        this.parent = parent;
        this.checker = checker;
        this.downloader = new UpdateDownloader();
    }
    
    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        
        int centerX = width / 2;
        int centerY = height / 2;
        
        if (downloadComplete) {
            // show restart button even though downloading flag still true
            buttonList.add(new GuiButton(3, centerX - 75, centerY + 115, 150, 20, "Restart now"));
        } else if (downloading) {
            // still in-progress
            buttonList.add(new GuiButton(2, centerX - 50, centerY + 80, 100, 20, "Cancel"));
        } else {
            buttonList.add(new GuiButton(0, centerX - 100, centerY + 60, 95, 20, "Update"));
            buttonList.add(new GuiButton(1, centerX + 5, centerY + 60, 95, 20, "Skip"));
        }
    }
    
    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case 0: // Cập nhật
                startDownload();
                break;
            case 1: // Bỏ qua
                mc.displayGuiScreen(parent);
                break;
            case 2: // Hủy download
                downloading = false;
                downloadComplete = false;
                mc.displayGuiScreen(parent);
                break;
        }
    }
    
    private void startDownload() {
        downloading = true;
        // run GUI changes on main thread
        mc.addScheduledTask(() -> initGui());
        
        downloader.downloadUpdate(checker.getDownloadUrl(), new UpdateDownloader.UpdateCallback() {
            @Override
            public void onProgress(int percent, String status) {
                // nothing special; drawScreen reads downloader state directly
            }
            
            @Override
            public void onComplete(java.io.File file) {
                // schedule GUI update on game thread
                mc.addScheduledTask(() -> {
                    // keep downloading flag true so progress bar stays visible
                    downloadComplete = true;
                    initGui();
                });
            }
            
            @Override
            public void onError(String error) {
                mc.addScheduledTask(() -> {
                    Client.error("Update download failed: {}", error);
                    downloading = false;
                    mc.displayGuiScreen(parent);
                });
            }
        });
    }
    
    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        
        int centerX = width / 2;
        int centerY = height / 2 - 40;
        
        // Title
        String title = "New version available!";
        drawCenteredString(fontRendererObj, title, centerX, centerY, 0xFFFFFF);
        
        // Version info
        String versionText = "Latest version: " + checker.getLatestVersion();
        drawCenteredString(fontRendererObj, versionText, centerX, centerY + 20, 0x00FF00);
        
        if (downloading) {
            // Progress bar
            int progress = downloader.getProgress();
            String status = downloader.getStatus();
            
            drawCenteredString(fontRendererObj, status, centerX, centerY + 40, 0xFFFFFF);
            
            int barWidth = 200;
            int barHeight = 20;
            int barX = centerX - barWidth / 2;
            int barY = centerY + 55;
            
            // Background
            drawRect(barX, barY, barX + barWidth, barY + barHeight, 0xFF333333);
            
            // Progress
            int progressWidth = (int) (barWidth * (progress / 100.0));
            drawRect(barX, barY, barX + progressWidth, barY + barHeight, Client.getMainColor(255));
            
            // Text
            String progressText = progress + "%";
            int textX = centerX - fontRendererObj.getStringWidth(progressText) / 2;
            int textY = barY + (barHeight - 8) / 2;
            fontRendererObj.drawString(progressText, textX, textY, 0xFFFFFF);
            
            if (progress >= 100) {
                drawCenteredString(fontRendererObj, "Click button below to restart", centerX, centerY + 100, 0xFFFF00);
                // keep downloading flag true, rely on downloadComplete to show restart
                buttonList.clear();
                buttonList.add(new GuiButton(3, centerX - 75, centerY + 115, 150, 20, "Restart now"));
            }
        } else {
            // Changelog preview
            String[] changelogLines = formatChangelog(checker.getChangelog());
            int lineY = centerY + 40;
            for (int i = 0; i < Math.min(changelogLines.length, 3); i++) {
                drawCenteredString(fontRendererObj, changelogLines[i], centerX, lineY, 0xAAAAAA);
                lineY += 12;
            }
        }
        
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
    
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            for (GuiButton button : buttonList) {
                if (button.id == 3 && button.mousePressed(mc, mouseX, mouseY)) {
                    // Restart button
                    downloader.applyUpdate();
                    // reset flags so if someone somehow returns this screen it won't loop
                    downloading = false;
                    downloadComplete = false;
                    return;
                }
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }
    
    private String[] formatChangelog(String changelog) {
        if (changelog == null || changelog.isEmpty()) {
            return new String[]{"No changelog available"};
        }
        
        String[] lines = changelog.split("\n");
        String[] result = new String[Math.min(lines.length, 5)];
        for (int i = 0; i < result.length; i++) {
            String line = lines[i].trim();
            if (line.length() > 50) {
                line = line.substring(0, 47) + "...";
            }
            result[i] = line;
        }
        return result;
    }
    
    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }
    
    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }
}
