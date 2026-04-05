package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.world.WorldSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

import javax.sound.sampled.*;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

/**
 * TriggerSoundModule
 * ==================
 * Radar-style HUD module for sce Client 1.8.9 PvP.
 *
 * Detects:
 *   - Nearby enemies      → plays enemy.ogg
 *   - Incoming projectiles → plays projectile.ogg
 *   - Dropped resources   → plays vip_resource.ogg (emerald/diamond)
 *                                    basic_resource.ogg (gold/iron)
 *
 * Renders an expanding, fading concentric-arc "sound wave" at the
 * bottom-centre of the screen whenever a trigger fires.
 *
 * Audio files are loaded from:
 *   /assets/minecraft/sceclient/sounds/<name>.ogg
 * via the classpath (no vanilla SoundHandler involvement).
 */
public class TriggerSoundModule extends IModuleRenderer {

    public static TriggerSoundModule INSTANCE;

    // ── Settings ─────────────────────────────────────────────────────────────
    public final Setting alertGreeting;
    public final Setting alertHostile;
    public final Setting alertHostiles;
    public final Setting alertProjectile;
    public final Setting alertExplosive;
    public final Setting alertBedLost;
    public final Setting alertAreaSecured;
    public final Setting alertLowHealth;
    public final Setting alertHeavyGear;
    public final Setting alertGearUpdated;

    public final Setting showVisualWave;

    public final Setting enemyRadius;
    public final Setting projectileRadius;
    public final Setting alertCooldown;

    // ── Detection state ───────────────────────────────────────────────────────
    /** UUIDs of enemies currently inside the alert radius. */
    private final Set<UUID>    trackedEnemies     = new HashSet<>();
    /** Entity IDs of projectiles we already alerted on. */
    private final Set<Integer> trackedProjectiles = new HashSet<>();
    
    private boolean wasLowHealth = false;
    private boolean hasDiamondArmor = false;
    private int lastArmorEnchantLevel = 0;
    private static boolean hasGreeted = false;
    private static boolean sessionGreeted = false;

    // ── Wave render state ─────────────────────────────────────────────────────
    /** Epoch-ms when the last trigger fired; 0 = never triggered yet. */
    private long triggerTimeMs = 0L;
    // ── Audio state ───────────────────────────────────────────────────────────
    /** The Clip currently playing; interrupted when a new sound fires. */
    private static volatile Clip currentClip = null;
    /** True while audio is actively playing. */
    private static volatile boolean soundPlaying = false;
    /** Epoch-ms when the current clip started (set just before clip.start()). */
    private static volatile long soundStartMs = 0L;
    /** Duration in ms of the current clip (0 if unknown). */
    private static volatile long soundDurationMs = 0L;
    /** Epoch-ms of the last projectile alert; 500 ms cooldown prevents earrape. */
    private long lastProjectileAlertTime = 0L;

    public TriggerSoundModule() {
        super("Command Center", Category.COMBAT);

        new Setting(this, "Alerts");
        this.alertGreeting     = new Setting(this, "Greeting").setDefault(true);
        this.alertHostile      = new Setting(this, "1 Enemy").setDefault(true);
        this.alertHostiles     = new Setting(this, "Multi Enemies").setDefault(true);
        this.alertProjectile   = new Setting(this, "Projectiles").setDefault(true);
        this.alertExplosive    = new Setting(this, "Explosives").setDefault(true);
        this.alertBedLost      = new Setting(this, "Bed Lost").setDefault(true);
        this.alertAreaSecured  = new Setting(this, "Area Secured").setDefault(true);
        this.alertLowHealth    = new Setting(this, "Low Health").setDefault(true);
        this.alertHeavyGear    = new Setting(this, "Diamond Armor").setDefault(true);
        this.alertGearUpdated  = new Setting(this, "Gear Upgraded").setDefault(true);

        this.showVisualWave    = new Setting(this, "Show Wave").setDefault(true);

        new Setting(this, "Range & Timing");
        this.enemyRadius = new Setting(this, "Enemy Radius")
                .setDefault(10.0f).setRange(5.0f, 30.0f, 1.0f);
        this.projectileRadius = new Setting(this, "Projectile Radius")
                .setDefault(15.0f).setRange(5.0f, 30.0f, 1.0f);
        this.alertCooldown = new Setting(this, "Alert Cooldown (s)")
                .setDefault(0.5f).setRange(0.1f, 10.0f, 0.1f);

        TriggerSoundModule.INSTANCE = this;
    }

    // ── Tick (20 TPS) ─────────────────────────────────────────────────────────

    /**
     * Called once per game tick from {@code MixinMinecraft#onRunTick}.
     * Runs all three detection passes: enemies, projectiles, resource items.
     */
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();

        // ─ Main Menu Greeting ────────────────────────────────────────────────
        boolean isMainMenu = mc.currentScreen instanceof net.minecraft.client.gui.GuiMainMenu || 
                             mc.currentScreen instanceof me.ethan.sceclient.gui.GuiTacticalMainMenu;

        if (isMainMenu && !hasGreeted) {
            hasGreeted = true; // Set to true IMMEDIATELY to prevent spamming
            if (alertGreeting.getBoolean() && !sessionGreeted) {
                trigger("greeting player.wav");
                sessionGreeted = true;
            }
        }

        // Stop background music when entering a world
        if (mc.theWorld != null) {
            if (hasGreeted) {
                // We just entered a world from the menu
                me.ethan.sceclient.music.MusicManager.get().stop();
                hasGreeted = false; 
                trackedEnemies.clear();
                trackedProjectiles.clear();
            }
        } else {
            // Not in a world, clear lists so they are fresh for next session
            trackedEnemies.clear();
            trackedProjectiles.clear();
            return;
        }

        if (mc.thePlayer == null || !ModuleConfig.INSTANCE.isEnabled(this)) return;

        // ─ Guard: skip entirely when spectating (dead → spec) or in a lobby
        // Most minigame lobbies grant flight (allowFlying=true) while actual
        // BedWars/Practice rounds keep the player in flight-less survival.
        WorldSettings.GameType gameType = mc.playerController.getCurrentGameType();
        if (gameType == WorldSettings.GameType.SPECTATOR) {
            trackedEnemies.clear();
            trackedProjectiles.clear();
            return;
        }
        // Lobby heuristic: flight enabled in survival = waiting area / hub
        if (gameType == WorldSettings.GameType.SURVIVAL && mc.thePlayer.capabilities.allowFlying) {
            trackedEnemies.clear();
            trackedProjectiles.clear();
            return;
        }

        // Lobby heuristic: skip entirely when in a lobby or waiting area
        if (isLobby()) {
            trackedEnemies.clear();
            trackedProjectiles.clear();
            return;
        }

        float radius = enemyRadius.getFloat();
        EntityPlayer self = mc.thePlayer;

        // ─ Player State Detection (Health, Armor, Enchants) ─────────────────
        if (self.ticksExisted < 10) {
            wasLowHealth = (self.getHealth() / self.getMaxHealth()) <= 0.3f;
            hasDiamondArmor = false;
            lastArmorEnchantLevel = 0;
            for (ItemStack armor : self.inventory.armorInventory) {
                if (armor != null && armor.getItem() instanceof ItemArmor) {
                    if (((ItemArmor) armor.getItem()).getArmorMaterial() == ItemArmor.ArmorMaterial.DIAMOND) hasDiamondArmor = true;
                    lastArmorEnchantLevel += net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.enchantment.Enchantment.protection.effectId, armor);
                }
            }
        } else {
            float healthPct = self.getHealth() / self.getMaxHealth();
            if (healthPct <= 0.3f) {
                if (!wasLowHealth && !self.isDead && healthPct > 0) {
                    if (alertLowHealth.getBoolean()) trigger("Warning, unstable status detected.wav");
                    wasLowHealth = true;
                }
            } else wasLowHealth = false;

            boolean currentDiamond = false;
            int currentEnchantLevel = 0;
            for (ItemStack armor : self.inventory.armorInventory) {
                if (armor != null && armor.getItem() instanceof ItemArmor) {
                    if (((ItemArmor) armor.getItem()).getArmorMaterial() == ItemArmor.ArmorMaterial.DIAMOND) currentDiamond = true;
                    currentEnchantLevel += net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.enchantment.Enchantment.protection.effectId, armor);
                }
            }
            if (currentDiamond && !hasDiamondArmor && alertHeavyGear.getBoolean()) trigger("heavy gear, Updated.wav");
            if (currentEnchantLevel > lastArmorEnchantLevel && alertGearUpdated.getBoolean()) trigger("gear, Updated.wav");
            hasDiamondArmor = currentDiamond;
            lastArmorEnchantLevel = currentEnchantLevel;
        }

        // ─ 1. Enemy detection ───────────────────────────────────────────────
        if (alertHostile.getBoolean() || alertHostiles.getBoolean()) {
            // Hysteresis removal: drop enemies that left the (radius + 2) bubble or died
            double hysteresisSq = (radius + 2.0) * (radius + 2.0);
            Iterator<UUID> uit = trackedEnemies.iterator();
            while (uit.hasNext()) {
                UUID id = uit.next();
                Entity e = mc.theWorld.getPlayerEntityByUUID(id);
                if (e == null || e.isDead || e.getDistanceSqToEntity(self) > hysteresisSq)
                    uit.remove();
            }

            int newEnemies = 0;
            int totalEnemies = 0;

            for (Object rawEnt : mc.theWorld.playerEntities) {
                if (!(rawEnt instanceof EntityPlayer)) continue;
                EntityPlayer ep = (EntityPlayer) rawEnt;
                if (ep == self || ep.isDead) continue;

                // Skip NPCs: they are not in the server's NetworkPlayerInfo list
                if (mc.getNetHandler() != null
                        && mc.getNetHandler().getPlayerInfo(ep.getGameProfile().getId()) == null)
                    continue;

                // Skip teammates
                if (isTeammate(self, ep)) continue;

                // Skip naked players (no armor + no held item) — likely NPCs / lobby bots
                if (!hasAnyEquipment(ep)) continue;

                    // Trigger
                    if (self.getDistanceSqToEntity(ep) <= radius * radius) {
                        totalEnemies++;
                        if (!trackedEnemies.contains(ep.getUniqueID())) {
                            trackedEnemies.add(ep.getUniqueID());
                            // Suppress alert sound if we just joined the world
                            if (self.ticksExisted > 40) {
                                newEnemies++;
                            }
                        }
                    }
            }
            if (newEnemies > 0) {
                if (totalEnemies == 1 && alertHostile.getBoolean()) trigger("hostile.wav");
                else if (totalEnemies > 1 && alertHostiles.getBoolean()) trigger("hostiles.wav");
            }
        }

        // ─ 2. Projectile detection ───────────────────────────────────────────
        if (alertProjectile.getBoolean() || alertExplosive.getBoolean()) {
            final double PROJ_RADIUS_SQ = projectileRadius.getFloat() * projectileRadius.getFloat();

            // Clean up dead / despawned projectiles
            Iterator<Integer> pit = trackedProjectiles.iterator();
            while (pit.hasNext()) {
                Entity e = mc.theWorld.getEntityByID(pit.next());
                if (e == null || e.isDead) pit.remove();
            }

            try {
                for (int i = 0; i < mc.theWorld.loadedEntityList.size(); i++) {
                    Entity ent = (Entity) mc.theWorld.loadedEntityList.get(i);
                    boolean isArrow      = ent instanceof EntityArrow;
                    boolean isThrowable  = ent instanceof EntityThrowable;
                    boolean isFireball   = ent instanceof EntityFireball;
                    boolean isTNT        = ent instanceof EntityTNTPrimed;
                    if (!isArrow && !isThrowable && !isFireball && !isTNT) continue;
                    if (ent.isDead) continue;

                    // ── Skip projectiles fired by the local player or teammates ──────────
                    Entity shooter = null;
                    if (isArrow)          shooter = ((EntityArrow) ent).shootingEntity;
                    else if (isThrowable) shooter = ((EntityThrowable) ent).getThrower();
                    else if (isFireball)  shooter = ((EntityFireball) ent).shootingEntity;

                    // Heuristic for all projectiles if shooter is unknown (common on client)
                    if (shooter == null && ent.ticksExisted < 10) {
                        shooter = mc.theWorld.getClosestPlayerToEntity(ent, 5.0);
                    }

                    if (shooter == self) continue;
                    if (shooter instanceof EntityPlayer && isTeammate(self, (EntityPlayer) shooter)) continue;
                    // (TNT has no shooter — always alert)

                    if (self.getDistanceSqToEntity(ent) > PROJ_RADIUS_SQ) continue;
                    if (trackedProjectiles.contains(ent.getEntityId())) continue;

                    // Arrows stuck in the ground — skip
                    if (isArrow) {
                        EntityArrow arr = (EntityArrow) ent;
                        if (Math.abs(arr.motionX) <= 0.05
                                && Math.abs(arr.motionY) <= 0.05
                                && Math.abs(arr.motionZ) <= 0.05) continue;
                    }

                    long nowMs = System.currentTimeMillis();
                    if (nowMs - lastProjectileAlertTime < (long)(alertCooldown.getFloat() * 1000L)) continue;

                    // TNT: alert as soon as it enters range (it explodes, no direction needed)
                    // Others: only if moving toward player
                    boolean shouldAlert = isTNT || isMovingToward(ent, self);
                    if (shouldAlert) {
                        // Silently track existing projectiles on world join to avoid spam
                        if (self.ticksExisted < 40) {
                            trackedProjectiles.add(ent.getEntityId());
                            continue;
                        }
                        
                        lastProjectileAlertTime = nowMs;
                        if (isFireball || isTNT) {
                            if (alertExplosive.getBoolean()) trigger("Explosive Object Incoming.wav");
                        } else {
                            if (alertProjectile.getBoolean()) trigger("Projectile incoming.wav");
                        }
                        trackedProjectiles.add(ent.getEntityId());
                    }
                }
            } catch (ConcurrentModificationException ignored) { /* next tick */ }
        }
    }

    // ── Chat / Event detection ────────────────────────────────────────────────
    public void onChatMessage(String msg) {
        if (msg == null || !ModuleConfig.INSTANCE.isEnabled(this)) return;
        
        // Strip formatting codes before matching
        String plain = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(msg);
        String lower = plain.toLowerCase().trim();
        
        Minecraft mc = Minecraft.getMinecraft();
        String myName = (mc.getSession() != null) ? mc.getSession().getUsername().toLowerCase() : "";

        // DEBUG: Capture all chat messages in Bedwars to help identify the exact phrase
        if (isBedwars()) {
            System.out.println("[TriggerSoundModule] [DEBUG] Chat: [" + plain + "]");
        }

        // Bed lost detection
        if (lower.contains("your bed was destroyed") 
            || lower.contains("giường của bạn đã bị phá hủy") 
            || lower.contains("giường của bạn đã bị phá bởi")
            || lower.contains("giường của bạn đã bị đập")
            || lower.contains("giường của bạn đã bị")) { // Broad catch-all for Vietnamese Bed Lost
            
            System.out.println("[TriggerSoundModule] [DEBUG] Bed Lost Match Found!");
            if (alertBedLost.getBoolean()) trigger("bed lost sound.wav");
        }
        
        // Final kill / Area secured / Team Elimination
        boolean isFinalKill = lower.contains("final kill");
        boolean killedByMe = !myName.isEmpty() && (lower.contains("by " + myName) || lower.contains("bởi " + myName));
        boolean teamEliminated = lower.contains("elimination >") && lower.contains("bị loại khỏi trận đấu");

        if ((isFinalKill && killedByMe) || (teamEliminated && isBedwars())) {
            System.out.println("[TriggerSoundModule] [DEBUG] Area Secured Match Found!");
            if (alertAreaSecured.getBoolean()) trigger("Area secured.wav");
        }
    }

    // ── IModuleRenderer ───────────────────────────────────────────────────────

    /**
     * Returns 0 — this module has no fixed HUD box to position.
     * It renders the wave directly at screen bottom-centre.
     */
    /** Bounding box width fed to the HUD editor. */
    @Override
    public int getWidth() { return 210; }

    /** Bounding box height fed to the HUD editor. */
    @Override
    public int getHeight() { return 24; }

    /**
     * Renders a horizontal glow bar that:
     *   1. Expands quickly from zero when a trigger fires (pop-in, 280 ms).
     *   2. Shrinks symmetrically toward the centre as the audio plays
     *      (width proportional to remaining playback time).
     *   3. Fades out smoothly (700 ms) after the sound ends.
     *   4. Shows a dim baseline in idle state so the widget is visible in
     *      the HUD editor.
     */
    @Override
    public void render(float x, float y) {
        if (!showVisualWave.getBoolean()) return;

        final float W        = getWidth();
        final float H        = getHeight();
        final float PAD      = 6f;
        final long  nowMs    = System.currentTimeMillis();

        // ── State ─────────────────────────────────────────────────────────────
        final boolean isPlaying      = soundPlaying;
        final long    elapsed        = (triggerTimeMs > 0) ? nowMs - triggerTimeMs : Long.MAX_VALUE;
        final boolean recentlyActive = triggerTimeMs > 0 && elapsed < 3500L;
        final boolean active         = isPlaying || recentlyActive;

        // ── Idle: hide entirely when not active ──────────────────────────────
        if (!active) {
            return;
        }

        // ── 1. Expand phase (0 → EXPAND_MS): bar pops in with slight overshoot ─
        // Alpha fade-out after sound ends
        final long FADE_MS = 700L;
        float alpha;
        if (!isPlaying && soundStartMs > 0 && soundDurationMs > 0) {
            long endMs       = soundStartMs + soundDurationMs;
            long fadeElapsed = nowMs - endMs;
            alpha = 1f - (float) fadeElapsed / FADE_MS;
            alpha = Math.max(0f, Math.min(1f, alpha));
        } else if (!isPlaying && triggerTimeMs > 0) {
            long fadeElapsed = elapsed - 800L;
            alpha = 1f - (float) Math.max(0L, fadeElapsed) / FADE_MS;
            alpha = Math.max(0f, Math.min(1f, alpha));
        } else {
            alpha = 1f;
        }

        if (alpha <= 0f) {
            GlStateManager.color(1f, 1f, 1f, 1f);
            return;
        }

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        // Pulsing sine-wave visualization (2 layers, mirroring VoiceAI)
        final float waveY  = y + H / 2f;
        float pulse  = 0.5f + 0.5f * (float) Math.sin(nowMs * 0.006f);
        float phase1 = (float)(nowMs * 0.008f);
        float pulse2 = 0.5f + 0.5f * (float) Math.sin(nowMs * 0.006f + Math.PI * 0.7);
        float phase2 = (float)(nowMs * 0.013f) + 1.5f;

        final Tessellator tess = Tessellator.getInstance();
        final WorldRenderer wr = tess.getWorldRenderer();

        // Layer 1 – primary wave (bright blue)
        wr.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 60; i++) {
            float norm    = i / 60.0f;
            float wx      = x + PAD + norm * (W - PAD * 2f);
            float taper   = (float) Math.sin(norm * Math.PI);
            float waveOff = (float) Math.sin(norm * (float)(Math.PI * 3) + phase1) * 7.0f * taper * pulse;
            // Only show top curve
            waveOff = -Math.abs(waveOff);
            int a = (int)(alpha * 0.9f * 255f);
            wr.pos(wx, waveY + waveOff, 0.0D).color(18, 140, 255, a).endVertex();
        }
        tess.draw();

        // Layer 2 – secondary wave (lighter cyan, faster phase)
        wr.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 60; i++) {
            float norm    = i / 60.0f;
            float wx      = x + PAD + norm * (W - PAD * 2f);
            float taper   = (float) Math.sin(norm * Math.PI);
            float waveOff = (float) Math.sin(norm * (float)(Math.PI * 5) + phase2) * 4.0f * taper * pulse2;
            // Only show top curve
            waveOff = -Math.abs(waveOff);
            int a = (int)(alpha * 0.5f * 255f);
            wr.pos(wx, waveY + waveOff, 0.0D).color(80, 200, 255, a).endVertex();
        }
        tess.draw();

        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();

        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /** Returns true if the current scoreboard suggests we are in a lobby/hub/s\u1EA3nh. */
    private boolean isLobby() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return true;
        
        net.minecraft.scoreboard.Scoreboard sb = mc.theWorld.getScoreboard();
        net.minecraft.scoreboard.ScoreObjective obj = sb.getObjectiveInDisplaySlot(1); // Sidebar
        
        if (obj != null) {
            String title = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(obj.getDisplayName()).toLowerCase();
            if (title.contains("lobby") || title.contains("hub") || title.contains("waiting") || title.contains("s\u1EA3nh")) return true;
            
            // Scan lines for lobby markers
            Collection<net.minecraft.scoreboard.Score> scores = sb.getSortedScores(obj);
            List<net.minecraft.scoreboard.Score> list = scores.stream().limit(15).collect(Collectors.toList());
            for (net.minecraft.scoreboard.Score s : list) {
                net.minecraft.scoreboard.ScorePlayerTeam team = sb.getPlayersTeam(s.getPlayerName());
                String line = net.minecraft.scoreboard.ScorePlayerTeam.formatPlayerName(team, s.getPlayerName());
                line = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(line).toLowerCase();
                if (line.contains("lobby") || line.contains("hub") || line.contains("waiting") || line.contains("s\u1EA3nh")) return true;
            }
        }
        return false;
    }

    /** Returns true if the current scoreboard sidebar title contains "Bedwars". */
    private boolean isBedwars() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return false;
        net.minecraft.scoreboard.Scoreboard sb = mc.theWorld.getScoreboard();
        net.minecraft.scoreboard.ScoreObjective obj = sb.getObjectiveInDisplaySlot(1); 
        if (obj != null) {
            String title = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(obj.getDisplayName());
            return title.toLowerCase().contains("bed wars") || title.toLowerCase().contains("bedwars");
        }
        return false;
    }



    /** Fires a sound and resets the visual wave. */
    private void trigger(String wavFile) {
        System.out.println("[TriggerSoundModule] Triggering sound: " + wavFile);
        triggerTimeMs   = System.currentTimeMillis();
        soundStartMs    = 0L;
        soundDurationMs = 0L;
        playSound(wavFile);
    }

    /**
     * Returns true if the player is wearing at least one piece of armour OR
     * is holding a weapon/item in hand.  Completely naked players (fresh
     * spawns, lobby NPCs) are ignored by enemy detection to avoid false alerts.
     */
    private static boolean hasAnyEquipment(EntityPlayer player) {
        if (player.getCurrentEquippedItem() != null) return true;
        for (ItemStack piece : player.inventory.armorInventory) {
            if (piece != null) return true;
        }
        return false;
    }

    /**
     * Returns true if {@code other} is on the same team as {@code self}.
     *
     * Checks (in order):
     *  1. Vanilla scoreboard team
     *  2. Colour-code prefix in display name (server-injected tab-list colour)
     *  3. Matching dyed leather armour colour — BedWars and many other minigames
     *     dye the team's leather helmet/chestplate/leggings/boots a unique colour.
     *     If both players share the same dyed-leather colour on any armour slot,
     *     they are treated as teammates.
     */
    private static boolean isTeammate(EntityPlayer self, EntityPlayer other) {
        // 1. Scoreboard
        if (self.isOnSameTeam(other)) return true;

        // 2. Name colour-code prefix (e.g. "§a" prefix injected by the server)
        String selfName  = self.getDisplayName().getFormattedText();
        String otherName = other.getDisplayName().getFormattedText();
        if (selfName.startsWith("\u00a7") && selfName.length() >= 2) {
            String code = selfName.substring(0, 2);
            if (otherName.startsWith(code)) return true;
        }

        // 3. Dyed leather armour (BedWars / SkyWars / factions with team kits)
        //    armorInventory: [0]=boots [1]=leggings [2]=chest [3]=helmet
        //    Default undyed leather colour is 10511680 — skip that.
        int selfColor  = getDyedArmorColor(self);
        int otherColor = getDyedArmorColor(other);
        if (selfColor != -1 && selfColor == otherColor) return true;

        return false;
    }

    /**
     * Returns the colour int of the first dyed leather armour piece found on
     * {@code player}, or -1 if the player has no dyed leather armour.
     * Checks slots in priority order: helmet (3), chestplate (2), leggings (1), boots (0).
     */
    private static final int DEFAULT_LEATHER_COLOR = 10511680;
    private static int getDyedArmorColor(EntityPlayer player) {
        int[] slots = { 3, 2, 1, 0 };
        for (int slot : slots) {
            ItemStack piece = player.inventory.armorInventory[slot];
            if (piece == null) continue;
            if (!(piece.getItem() instanceof ItemArmor)) continue;
            ItemArmor armor = (ItemArmor) piece.getItem();
            if (armor.getArmorMaterial() != ItemArmor.ArmorMaterial.LEATHER) continue;
            int color = armor.getColor(piece);
            if (color != DEFAULT_LEATHER_COLOR) return color;
        }
        return -1;
    }

    /**
     * Returns true when the projectile's velocity vector has a positive
     * component in the direction of the player (dot product > 0).
     */
    private static boolean isMovingToward(Entity proj, EntityPlayer self) {
        double dx = self.posX - proj.posX;
        double dy = self.posY - proj.posY;
        double dz = self.posZ - proj.posZ;
        return (proj.motionX * dx + proj.motionY * dy + proj.motionZ * dz) > 0;
    }

    /**
     * Plays a WAV file from the classpath in a short-lived daemon thread.
     * Uses {@link AudioSystem} directly — Minecraft's SoundHandler is never touched.
     *
     * @param filename e.g. "enemy.ogg"  (relative to /assets/minecraft/sceclient/sounds/)
     */
    private static void playSound(String filename) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // Stop any currently-playing clip before starting a new one
                    Clip prev = currentClip;
                    if (prev != null && prev.isRunning()) {
                        prev.stop();
                    }
                    String path = "/assets/minecraft/sceclient/sounds/" + filename;
                    InputStream raw = TriggerSoundModule.class.getResourceAsStream(path);
                    if (raw == null) {
                        System.err.println("[TriggerSoundModule] LỖI: Không tìm thấy file tại " + path);
                        return;
                    }
                    try (BufferedInputStream bis = new BufferedInputStream(raw);
                         AudioInputStream baseIn = AudioSystem.getAudioInputStream(bis)) {
                        
                        AudioFormat baseFormat = baseIn.getFormat();
                        System.out.println("[TriggerSoundModule] Định dạng gốc: " + baseFormat.toString());
                        
                        // Target format: PCM Signed, 16-bit, Little Endian
                        AudioFormat targetFormat = new AudioFormat(
                            AudioFormat.Encoding.PCM_SIGNED,
                            baseFormat.getSampleRate(),
                            16,
                            baseFormat.getChannels(),
                            baseFormat.getChannels() * 2,
                            baseFormat.getSampleRate(),
                            false
                        );
                        
                        try (AudioInputStream audioIn = AudioSystem.getAudioInputStream(targetFormat, baseIn)) {
                            Clip clip = AudioSystem.getClip();
                            clip.open(audioIn);
                            long clipDurationMs = clip.getMicrosecondLength() / 1000L;
                            // Start fading 1 s before the clip ends (min 200 ms into playback)
                            soundStartMs    = System.currentTimeMillis();
                            soundDurationMs = clipDurationMs;
                            currentClip  = clip;
                            soundPlaying = true;
                            clip.start();
                            Thread.sleep(clipDurationMs + 100L);
                            clip.close();
                            if (currentClip == clip) currentClip = null;
                        }
                    }
                } catch (UnsupportedAudioFileException e) {
                    System.err.println("[TriggerSoundModule] LỖI ĐỊNH DẠNG: Java không hỗ trợ file WAV này (" + filename + ").");
                    System.err.println("[TriggerSoundModule] -> Vui lòng convert file sang chuẩn '16-bit PCM WAV'.");
                } catch (Exception e) {
                    System.err.println("[TriggerSoundModule] LỖI khi đang cố phát âm thanh: " + filename);
                    e.printStackTrace();
                }
                finally { soundPlaying = false; }
            }
        }, "sce-trigger-sound");
        t.setDaemon(true);
        t.start();
    }
    @Override
    public net.minecraft.util.ResourceLocation getIcon() {
        return new net.minecraft.util.ResourceLocation("sceclient/icons/modules/triggersound.png");
    }
}
