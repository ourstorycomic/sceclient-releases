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
        
        if (!downloading) {
            buttonList.add(new GuiButton(0, centerX - 100, centerY + 60, 95, 20, "Cập nhật"));
            buttonList.add(new GuiButton(1, centerX + 5, centerY + 60, 95, 20, "Bỏ qua"));
        } else {
            buttonList.add(new GuiButton(2, centerX - 50, centerY + 80, 100, 20, "Hủy"));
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
                mc.displayGuiScreen(parent);
                break;
        }
    }
    
    private void startDownload() {
        downloading = true;
        initGui();
        
        downloader.downloadUpdate(checker.getDownloadUrl(), new UpdateDownloader.UpdateCallback() {
            @Override
            public void onProgress(int percent, String status) {
                // GUI sẽ tự động hiển thị progress
            }
            
            @Override
            public void onComplete(java.io.File file) {
                // Hiển thị nút restart
                downloading = false;
                initGui();
            }
            
            @Override
            public void onError(String error) {
                Client.error("Update download failed: {}", error);
                downloading = false;
                mc.displayGuiScreen(parent);
            }
        });
    }
    
    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        
        int centerX = width / 2;
        int centerY = height / 2 - 40;
        
        // Title
        String title = "Phiên bản mới có sẵn!";
        drawCenteredString(fontRendererObj, title, centerX, centerY, 0xFFFFFF);
        
        // Version info
        String versionText = "Phiên bản mới: " + checker.getLatestVersion();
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
                drawCenteredString(fontRendererObj, "Nhấn nút bên dưới để khởi động lại", centerX, centerY + 100, 0xFFFF00);
                buttonList.clear();
                buttonList.add(new GuiButton(3, centerX - 75, centerY + 115, 150, 20, "Khởi động lại ngay"));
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
                    return;
                }
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }
    
    private String[] formatChangelog(String changelog) {
        if (changelog == null || changelog.isEmpty()) {
            return new String[]{"Không có thông tin thay đổi"};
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
