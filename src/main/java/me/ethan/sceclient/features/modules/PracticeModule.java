package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.practice.PracticeModeType;
import me.ethan.sceclient.features.practice.PracticeSessionManager;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Packet;
import net.minecraft.util.ChatComponentText;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Locale;

public class PracticeModule extends Module {
    public static PracticeModule INSTANCE;
    private static final Logger LOGGER = LogManager.getLogger("PracticeMode");

    private final PracticeSessionManager sessionManager = PracticeSessionManager.getInstance();
    private final Setting practiceY;
    private final Setting hideRealPlayers;

    public PracticeModule() {
        super("Practice Mode", Category.COMBAT, -1, false);
        INSTANCE = this;
        new Setting(this, "Practice Core");
        this.practiceY = new Setting(this, "Practice Y").setDefault(250).setRange(160, 300, 1);
        this.hideRealPlayers = new Setting(this, "Hide Real Players").setDefault(true);
    }

    /**
     * Core practice tick hook called from MixinMinecraft every client tick.
     */
    public void onTick() {
        this.sessionManager.tick();

        if (!this.sessionManager.isActive() && ModuleConfig.INSTANCE.isEnabled(this)) {
            ModuleConfig.INSTANCE.setEnabled(this, false);
        }
        
        // --- Emergency Exit: Real Body Damage Detection ---
        if (this.sessionManager.isActive() && Minecraft.getMinecraft().thePlayer != null) {
            Minecraft mc = Minecraft.getMinecraft();
            // In 1.8.9, hurtTime reaches maxHurtTime (usually 10 or 20) on hit
            // We check for == max - 1 to catch it immediately as it turns red
            if (mc.thePlayer.hurtTime == mc.thePlayer.maxHurtTime - 1 && mc.thePlayer.maxHurtTime > 0) {
                if (!this.sessionManager.isDamageExpected()) {
                    LOGGER.warn("Emergency exit: Real body took unexpected damage!");
                    stopPractice("\u00a7cReal body took damage! Practice ended for safety.");
                }
            }
        }

        // Infinite blocks logic
        if (this.sessionManager.isActive() && (this.sessionManager.getActiveMode() == PracticeModeType.CLUTCH || this.sessionManager.getActiveMode() == PracticeModeType.BRIDGE)) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer != null) {
                net.minecraft.item.ItemStack held = mc.thePlayer.getHeldItem();
                if (held != null && held.getItem() instanceof net.minecraft.item.ItemBlock) {
                    held.stackSize = 64;
                }
            }
        }
    }

    public boolean startPracticeFromMenu(PracticeModeType mode) {
        if (mode == null) {
            return false;
        }

        if (!this.sessionManager.enter(mode, this.practiceY.getInt())) {
            sendStatus("\u00a7cPractice can only start in multiplayer.");
            return false;
        }

        ModuleConfig.INSTANCE.setEnabled(this, true);
        sendStatus("\u00a7aStarted \u00a7f" + mode.getDisplayName() + "\u00a7a. Use slot 9 bed to exit.");
        return true;
    }

    public void stopPractice(String reason) {
        if (this.sessionManager.isActive()) {
            this.sessionManager.exit(true);
        }

        ModuleConfig.INSTANCE.setEnabled(this, false);

        if (reason != null && !reason.isEmpty()) {
            sendStatus("\u00a7e" + reason);
        }
    }

    public boolean handlePracticeRightClick() {
        if (!this.sessionManager.isActive()) {
            return false;
        }

        if (!this.sessionManager.handleExitItemUse()) {
            return this.sessionManager.handleModeRightClick();
        }

        ModuleConfig.INSTANCE.setEnabled(this, false);
        sendStatus("\u00a7cPractice ended.");
        return true;
    }

    public boolean handleRightClickExitItem() {
        return handlePracticeRightClick();
    }

    public boolean handlePracticeLeftClick() {
        if (!this.sessionManager.isActive()) {
            return false;
        }

        return this.sessionManager.handleLeftClick();
    }

    public boolean shouldBlockOutgoingPacket(Packet packet) {
        return this.sessionManager.shouldCancelOutgoing(packet);
    }

    public boolean shouldHideRealPlayers() {
        return this.hideRealPlayers.getBoolean() && this.sessionManager.isActive();
    }

    public boolean isPracticeNPC(int entityId) {
        return this.sessionManager.isVirtualEntity(entityId);
    }

    public void handleClutchEntityHit(int entityId) {
        this.sessionManager.handleClutchPlayerAttack(entityId);
    }

    public boolean isPracticeActive() {
        return this.sessionManager.isActive();
    }

    public void registerPlacedBlock(net.minecraft.util.BlockPos pos) {
        this.sessionManager.registerPlacedBlock(pos);
    }

    public void registerBrokenBlock(net.minecraft.util.BlockPos pos) {
        this.sessionManager.registerBrokenBlock(pos);
    }

    public PracticeModeType getActiveMode() {
        return this.sessionManager.getActiveMode();
    }

    /**
     * Called by packet hooks when the real server starts a new game flow.
     */
    public void onServerTransitionPacket(String packetName) {
        if (!this.sessionManager.isActive()) {
            return;
        }

        LOGGER.info("Stopping practice due to transition packet: {}", packetName);
        stopPractice("Server transition detected.");
    }

    /**
     * Called from chat hook to exit practice when an actual match starts.
     */
    public void onChatMessage(String msg) {
        if (!this.sessionManager.isActive() || msg == null || msg.isEmpty()) {
            return;
        }

        String lower = msg.toLowerCase(Locale.ROOT);

        if (containsAny(lower,
            "the game starts in",
            "protect your bed",
            "match started",
            "fight!",
            "teleporting",
            "starting in")) {
            stopPractice("Match start detected.");
        }
    }

    private boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }

        return false;
    }

    private void sendStatus(String line) {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText("\u00a7b[Practice] " + line));
        }
    }

    public void onServerTeleport() {
        if (this.sessionManager != null && this.sessionManager.isActive()) {
            this.sessionManager.exit(false);
            if (Minecraft.getMinecraft().thePlayer != null) {
                Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("\u00a7cPractice Mode cancelled due to Server teleport request."));
            }
        }
    }
}
