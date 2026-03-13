package me.ethan.sceclient.gui;

import me.ethan.sceclient.utils.AccountStorage;
import me.ethan.sceclient.utils.MicrosoftAuthService;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.Session;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

/**
 * Two-tab account manager GUI.
 *  – Microsoft tab : OAuth device-code flow (requires owning the game)
 *  – Offline tab   : sets a local "legacy" session (cracked/offline)
 *
 * Open by clicking the player-head avatar in the main menu.
 */
public class GuiAccountManager extends net.minecraft.client.gui.GuiScreen {

    private final net.minecraft.client.gui.GuiScreen parent;

    // Active tab: 0 = Microsoft, 1 = Offline
    private int activeTab = 0;

    // ---- Microsoft auth state ----
    private enum MsState { IDLE, LOADING, WAITING, SUCCESS, ERROR }
    private volatile MsState  msState        = MsState.IDLE;
    private volatile String   userCode       = null;
    private volatile String   verificationUri = null;
    private volatile String   statusMessage  = "";

    // ---- Offline tab ----
    private GuiTextField usernameField;

    // ---- Cached button references for enable/disable ----
    private GuiButton btnMsLogin;
    private GuiButton btnCopyCode;
    private GuiButton btnOfflinePlay;

    // ---- Button IDs ----
    private static final int BTN_TAB_MS      = 0;
    private static final int BTN_TAB_OFFLINE = 1;
    private static final int BTN_MS_LOGIN    = 2;
    private static final int BTN_COPY_CODE   = 3;
    private static final int BTN_OFFLINE_PLAY = 4;
    private static final int BTN_BACK        = 5;

    public GuiAccountManager(net.minecraft.client.gui.GuiScreen parent) {
        this(parent, 0);
    }

    public GuiAccountManager(net.minecraft.client.gui.GuiScreen parent, int initialTab) {
        this.parent    = parent;
        this.activeTab = initialTab;
    }

    // =========================================================================
    // Init
    // =========================================================================

    @Override
    public void initGui() {
        super.initGui();
        buttonList.clear();
        usernameField = null;

        // Back
        buttonList.add(new GuiButton(BTN_BACK, 10, 10, 50, 20, "< Back"));

        // Tabs
        int tabY  = 45;
        int tabW  = 100;
        int tabX0 = width / 2 - tabW - 2;
        int tabX1 = width / 2 + 2;
        buttonList.add(new GuiButton(BTN_TAB_MS,      tabX0, tabY, tabW, 20, "Microsoft"));
        buttonList.add(new GuiButton(BTN_TAB_OFFLINE, tabX1, tabY, tabW, 20, "Offline/Cracked"));

        int contentY = 90;

        if (activeTab == 0) {
            // --- Microsoft tab ---
            btnMsLogin = new GuiButton(BTN_MS_LOGIN,
                    width / 2 - 80, contentY + 30, 160, 20, "Login with Microsoft");
            btnMsLogin.enabled = (msState == MsState.IDLE || msState == MsState.SUCCESS
                    || msState == MsState.ERROR);
            buttonList.add(btnMsLogin);

            btnCopyCode = new GuiButton(BTN_COPY_CODE,
                    width / 2 - 40, contentY + 100, 80, 20, "Copy Code");
            btnCopyCode.visible = (msState == MsState.WAITING && userCode != null);
            buttonList.add(btnCopyCode);

        } else {
            // --- Offline tab ---
            usernameField = new GuiTextField(0, fontRendererObj,
                    width / 2 - 100, contentY + 15, 200, 20);
            usernameField.setMaxStringLength(16);
            usernameField.setFocused(true);

            btnOfflinePlay = new GuiButton(BTN_OFFLINE_PLAY,
                    width / 2 - 80, contentY + 50, 160, 20, "Play Offline");
            buttonList.add(btnOfflinePlay);
        }
    }

    // =========================================================================
    // Drawing
    // =========================================================================

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        // Title
        drawCenteredString(fontRendererObj, "Account Manager", width / 2, 18, 0xFFFFFF);

        // Tab highlight strip
        int tabY  = 45;
        int tabW  = 100;
        int tabX0 = width / 2 - tabW - 2;
        int tabX1 = width / 2 + 2;
        if (activeTab == 0) {
            drawRect(tabX0, tabY, tabX0 + tabW, tabY + 20, 0x55FFFFFF);
        } else {
            drawRect(tabX1, tabY, tabX1 + tabW, tabY + 20, 0x55FFFFFF);
        }

        // Separator line
        drawRect(width / 2 - 150, 70, width / 2 + 150, 71, 0x88FFFFFF);

        if (activeTab == 0) {
            drawMicrosoftTab();
        } else {
            drawOfflineTab();
        }

        // Current session footer
        Session current = mc.getSession();
        if (current != null) {
            drawString(fontRendererObj,
                    "Current account: \u00a7e" + current.getUsername(),
                    10, height - 20, 0xAAAAAA);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawMicrosoftTab() {
        int cy = 90;
        switch (msState) {
            case IDLE:
                drawCenteredString(fontRendererObj,
                        "Sign in with your Microsoft account to play online.",
                        width / 2, cy, 0xAAAAAA);
                break;

            case LOADING:
                if (btnMsLogin != null) btnMsLogin.enabled = false;
                drawCenteredString(fontRendererObj,
                        "\u00a7eConnecting to Microsoft\u2026",
                        width / 2, cy, 0xFFFFFF);
                break;

            case WAITING:
                if (btnMsLogin != null) btnMsLogin.enabled = false;
                // Instructions
                drawCenteredString(fontRendererObj,
                        "1. Open a browser and go to:",
                        width / 2, cy, 0xAAAAAA);
                if (verificationUri != null)
                    drawCenteredString(fontRendererObj,
                            "\u00a7b" + verificationUri,
                            width / 2, cy + 13, 0xFFFFFF);

                drawCenteredString(fontRendererObj,
                        "2. Enter the code below:",
                        width / 2, cy + 35, 0xAAAAAA);
                if (userCode != null) {
                    // Big bold-style user code (drawn twice for shadow effect)
                    int codeX = width / 2 - fontRendererObj.getStringWidth(userCode) * 2 / 2;
                    GlStateManager.pushMatrix();
                    GlStateManager.scale(2f, 2f, 1f);
                    fontRendererObj.drawStringWithShadow(userCode,
                            (width / 2f) / 2f - fontRendererObj.getStringWidth(userCode) / 2f,
                            (cy + 50f) / 2f,
                            0xFFFFFF);
                    GlStateManager.popMatrix();
                }
                if (btnCopyCode != null) btnCopyCode.visible = true;

                drawCenteredString(fontRendererObj,
                        "\u00a7eWaiting for you to log in\u2026",
                        width / 2, cy + 115, 0xFFFFFF);
                break;

            case SUCCESS:
                if (btnMsLogin != null) btnMsLogin.enabled = true;
                drawCenteredString(fontRendererObj,
                        "\u00a7aSuccessfully logged in as \u00a7e"
                                + mc.getSession().getUsername() + "\u00a7a!",
                        width / 2, cy + 30, 0xFFFFFF);
                drawCenteredString(fontRendererObj,
                        "Close this screen and enjoy playing.",
                        width / 2, cy + 45, 0xAAAAAA);
                break;

            case ERROR:
                if (btnMsLogin != null) btnMsLogin.enabled = true;
                drawCenteredString(fontRendererObj,
                        "\u00a7cLogin failed:", width / 2, cy + 10, 0xFFFFFF);
                // Word-wrap the error (max ~50 chars per line)
                String err = statusMessage != null ? statusMessage : "Unknown error";
                int lineW = 260;
                java.util.List<String> lines = fontRendererObj.listFormattedStringToWidth(err, lineW);
                int lineY = cy + 25;
                for (String ln : lines) {
                    drawCenteredString(fontRendererObj, "\u00a7c" + ln, width / 2, lineY, 0xFFFFFF);
                    lineY += 11;
                }
                break;
        }
    }

    private void drawOfflineTab() {
        int cy = 90;
        drawCenteredString(fontRendererObj,
                "Enter a username to play in offline / cracked mode.",
                width / 2, cy, 0xAAAAAA);
        drawCenteredString(fontRendererObj, "Username:", width / 2, cy + 5, 0xAAAAAA);

        if (usernameField != null) {
            usernameField.drawTextBox();
        }

        if (!statusMessage.isEmpty()) {
            drawCenteredString(fontRendererObj, statusMessage, width / 2, cy + 80, 0xFFFFFF);
        }
    }

    // =========================================================================
    // Input
    // =========================================================================

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case BTN_TAB_MS:
                if (activeTab != 0) {
                    activeTab = 0;
                    statusMessage = "";
                    initGui();
                }
                break;

            case BTN_TAB_OFFLINE:
                if (activeTab != 1) {
                    activeTab = 1;
                    statusMessage = "";
                    initGui();
                }
                break;

            case BTN_MS_LOGIN:
                startMsLogin();
                break;

            case BTN_COPY_CODE:
                if (userCode != null) setClipboardString(userCode);
                break;

            case BTN_OFFLINE_PLAY:
                applyOfflineSession();
                break;

            case BTN_BACK:
                mc.displayGuiScreen(parent);
                break;
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (activeTab == 1 && usernameField != null) {
            usernameField.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        // ESC → go back
        if (keyCode == 1) {
            mc.displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
        if (activeTab == 1 && usernameField != null) {
            usernameField.textboxKeyTyped(typedChar, keyCode);
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (activeTab == 1 && usernameField != null) {
            usernameField.updateCursorCounter();
        }
    }

    // =========================================================================
    // Auth logic
    // =========================================================================

    private void startMsLogin() {
        msState        = MsState.LOADING;
        userCode       = null;
        verificationUri = null;
        statusMessage  = "";
        if (btnMsLogin != null) btnMsLogin.enabled = false;
        if (btnCopyCode != null) btnCopyCode.visible = false;

        Thread t = new Thread(() -> {
            try {
                MicrosoftAuthService.DeviceCodeResult dc =
                        MicrosoftAuthService.requestDeviceCode();
                userCode        = dc.userCode;
                verificationUri = dc.verificationUri;
                msState         = MsState.WAITING;

                // Auto-open browser
                try {
                    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                        Desktop.getDesktop().browse(new URI(dc.verificationUri));
                    }
                } catch (Exception ignored) {}

                MicrosoftAuthService.SessionResult sr =
                        MicrosoftAuthService.pollAndAuthenticate(dc, null);

                // Save account then apply
                AccountStorage.getInstance().addOrUpdateAccount(
                        AccountStorage.TYPE_MICROSOFT,
                        sr.session.getUsername(),
                        sr.session.getPlayerID(),
                        sr.session.getToken(),
                        sr.refreshToken);
                AccountStorage.applySession(sr.session);
                msState = MsState.SUCCESS;

            } catch (Exception e) {
                statusMessage = e.getMessage() != null ? e.getMessage() : e.toString();
                msState       = MsState.ERROR;
            }
        }, "SCE-MS-Auth");
        t.setDaemon(true);
        t.start();
    }

    private void applyOfflineSession() {
        if (usernameField == null) return;
        String name = usernameField.getText().trim();

        if (name.isEmpty()) {
            statusMessage = "\u00a7cUsername cannot be empty!";
            return;
        }
        if (name.length() < 3 || name.length() > 16) {
            statusMessage = "\u00a7cName must be 3–16 characters!";
            return;
        }
        try {
            // Offline UUID: same algorithm as Bukkit offline players
            java.util.UUID uuid = java.util.UUID.nameUUIDFromBytes(
                    ("OfflinePlayer:" + name).getBytes("UTF-8"));
            String uuidStr = uuid.toString();
            Session newSession = new Session(name, uuidStr, "0", "legacy");

            AccountStorage.getInstance().addOrUpdateAccount(
                    AccountStorage.TYPE_OFFLINE, name, uuidStr, "0", null);
            AccountStorage.applySession(newSession);
            statusMessage = "\u00a7aNow playing offline as \u00a7e" + name;
        } catch (Exception e) {
            statusMessage = "\u00a7cError: " + e.getMessage();
        }
    }
}
