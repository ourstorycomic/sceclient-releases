package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.Setting;
import me.ethan.sceclient.gui.utils.GuiUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.world.WorldSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

import javax.sound.sampled.*;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.*;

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
    public final Setting enemyAlert;
    public final Setting projectileAlert;
    public final Setting showVisualWave;
    public final Setting showLabel;

    public final Setting detectEmerald;
    public final Setting detectDiamond;
    public final Setting detectGold;
    public final Setting detectIron;

    public final Setting detectRadius;
    public final Setting itemCooldown;

    // ── Detection state ───────────────────────────────────────────────────────
    /** UUIDs of enemies currently inside the alert radius. */
    private final Set<UUID>    trackedEnemies     = new HashSet<>();
    /** Entity IDs of projectiles we already alerted on. */
    private final Set<Integer> trackedProjectiles = new HashSet<>();
    /** Per-item last-alert timestamps for anti-spam. */
    private final Map<net.minecraft.item.Item, Long> lastItemAlerts = new HashMap<>();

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

    // ── Constructor ───────────────────────────────────────────────────────────
    public TriggerSoundModule() {
        super("Sound Alert");

        new Setting(this, "Alerts");
        this.enemyAlert      = new Setting(this, "Enemy Alert").setDefault(true);
        this.projectileAlert = new Setting(this, "Projectile Alert").setDefault(true);
        this.showVisualWave  = new Setting(this, "Show Visual Wave").setDefault(true);
        this.showLabel       = new Setting(this, "Show Label").setDefault(false);

        new Setting(this, "Resources");
        this.detectEmerald = new Setting(this, "Detect Emerald").setDefault(true);
        this.detectDiamond = new Setting(this, "Detect Diamond").setDefault(true);
        this.detectGold    = new Setting(this, "Detect Gold").setDefault(false);
        this.detectIron    = new Setting(this, "Detect Iron").setDefault(false);

        new Setting(this, "Range & Timing");
        this.detectRadius = new Setting(this, "Detect Radius")
                .setDefault(10.0f).setRange(5.0f, 20.0f, 1.0f);
        this.itemCooldown = new Setting(this, "Item Cooldown (s)")
                .setDefault(15.0f).setRange(5.0f, 60.0f, 1.0f);

        TriggerSoundModule.INSTANCE = this;
    }

    // ── Tick (20 TPS) ─────────────────────────────────────────────────────────

    /**
     * Called once per game tick from {@code MixinMinecraft#onRunTick}.
     * Runs all three detection passes: enemies, projectiles, resource items.
     */
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) {
            trackedEnemies.clear();
            trackedProjectiles.clear();
            return;
        }
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;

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

        float radius = detectRadius.getFloat();
        EntityPlayer self = mc.thePlayer;

        // ─ 1. Enemy detection ───────────────────────────────────────────────
        if (enemyAlert.getBoolean()) {
            // Hysteresis removal: drop enemies that left the (radius + 2) bubble or died
            double hysteresisSq = (radius + 2.0) * (radius + 2.0);
            Iterator<UUID> uit = trackedEnemies.iterator();
            while (uit.hasNext()) {
                UUID id = uit.next();
                Entity e = mc.theWorld.getPlayerEntityByUUID(id);
                if (e == null || e.isDead || e.getDistanceSqToEntity(self) > hysteresisSq)
                    uit.remove();
            }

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
                if (self.getDistanceSqToEntity(ep) <= radius * radius
                        && !trackedEnemies.contains(ep.getUniqueID())) {
                    trigger("enemy.ogg");
                    trackedEnemies.add(ep.getUniqueID());
                }
            }
        }

        // ─ 2. Projectile detection ───────────────────────────────────────────
        if (projectileAlert.getBoolean()) {
            final double PROJ_RADIUS_SQ = 15.0 * 15.0;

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

                    // ── Skip projectiles fired by the local player ──────────
                    if (isArrow) {
                        if (((EntityArrow) ent).shootingEntity == self) continue;
                    } else if (isThrowable) {
                        if (((EntityThrowable) ent).getThrower() == self) continue;
                    } else if (isFireball) {
                        if (((EntityFireball) ent).shootingEntity == self) continue;
                    }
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
                    if (nowMs - lastProjectileAlertTime < 500L) continue;

                    // TNT: alert as soon as it enters range (it explodes, no direction needed)
                    // Others: only if moving toward player
                    boolean shouldAlert = isTNT || isMovingToward(ent, self);
                    if (shouldAlert) {
                        lastProjectileAlertTime = nowMs;
                        trigger("projectile.ogg");
                        trackedProjectiles.add(ent.getEntityId());
                    }
                }
            } catch (ConcurrentModificationException ignored) { /* next tick */ }
        }

        // ─ 3. Resource / item detection ─────────────────────────────────────
        long now       = System.currentTimeMillis();
        long cooldownMs = (long) (itemCooldown.getFloat() * 1000L);
        double radiusSq = radius * radius;

        try {
            for (int i = 0; i < mc.theWorld.loadedEntityList.size(); i++) {
                Object raw = mc.theWorld.loadedEntityList.get(i);
                if (!(raw instanceof EntityItem)) continue;
                EntityItem ei = (EntityItem) raw;
                if (ei.isDead) continue;
                if (self.getDistanceSqToEntity(ei) > radiusSq) continue;

                ItemStack stack = ei.getEntityItem();
                if (stack == null) continue;
                net.minecraft.item.Item item = stack.getItem();

                // Use numeric IDs — direct reference equality can fail in Forge
                int itemId = net.minecraft.item.Item.getIdFromItem(item);
                boolean vip   = (detectEmerald.getBoolean()
                                    && itemId == net.minecraft.item.Item.getIdFromItem(Items.emerald))
                             || (detectDiamond.getBoolean()
                                    && itemId == net.minecraft.item.Item.getIdFromItem(Items.diamond));
                boolean basic = (detectGold.getBoolean()
                                    && itemId == net.minecraft.item.Item.getIdFromItem(Items.gold_ingot))
                             || (detectIron.getBoolean()
                                    && itemId == net.minecraft.item.Item.getIdFromItem(Items.iron_ingot));
                if (!vip && !basic) continue;

                long lastAlert = lastItemAlerts.getOrDefault(item, 0L);
                if (now - lastAlert > cooldownMs) {
                    trigger(vip ? "vip_resource.ogg" : "basic_resource.ogg");
                    lastItemAlerts.put(item, now);
                }
            }
        } catch (ConcurrentModificationException ignored) { /* next tick */ }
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
        final float fullHalf = (W - PAD * 2f) / 2f;
        final float cx       = x + W / 2f;
        final float barY     = y + H - 8f;
        final long  nowMs    = System.currentTimeMillis();

        // ── State ─────────────────────────────────────────────────────────────
        final boolean isPlaying      = soundPlaying;
        final long    elapsed        = (triggerTimeMs > 0) ? nowMs - triggerTimeMs : Long.MAX_VALUE;
        final boolean recentlyActive = triggerTimeMs > 0 && elapsed < 3500L;
        final boolean active         = isPlaying || recentlyActive;

        // ── Idle: dim baseline so widget stays visible in HUD editor ──────────
        if (!active) {
            GlStateManager.enableBlend();
            GlStateManager.disableTexture2D();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            final float waveYIdle = y + H / 2f;
            WorldRenderer idleWr = Tessellator.getInstance().getWorldRenderer();
            idleWr.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            idleWr.pos(x + PAD, waveYIdle, 0).color(18, 70, 255, 50).endVertex();
            idleWr.pos(x + W - PAD, waveYIdle, 0).color(18, 70, 255, 50).endVertex();
            Tessellator.getInstance().draw();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            if (showLabel.getBoolean())
                mc.fontRendererObj.drawStringWithShadow("Sound Alert", x + PAD, y + 3f, 0x448899BB);
            GlStateManager.color(1f, 1f, 1f, 1f);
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
            int a = (int)(alpha * 0.5f * 255f);
            wr.pos(wx, waveY + waveOff, 0.0D).color(80, 200, 255, a).endVertex();
        }
        tess.draw();

        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();

        if (showLabel.getBoolean()) {
            int labelA = (int)(alpha * 210f);
            if (labelA > 0)
                mc.fontRendererObj.drawStringWithShadow("Sound Alert",
                        x + PAD, y + 3f, (labelA << 24) | 0x0099FF);
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    // ── Easing helpers ────────────────────────────────────────────────────────

    /**
     * Cubic ease-out with slight overshoot (c1 ≈ 1.70) so the bar
     * springs just past full-width then settles — gives a snappy pop-in feel.
     * Output is clamped to [0, 1] by the caller.
     */
    private static float easeOutBack(float x) {
        final float c1 = 1.70158f, c3 = c1 + 1f;
        float m = x - 1f;
        return 1f + c3 * m * m * m + c1 * m * m;
    }

    /**
     * Draws a horizontal glow bar centred at (cx, cy) using GL_TRIANGLE_STRIP.
     * Alpha tapers smoothly to zero at both tips for a soft rounded-end look.
     *
     * @param halfW  half the bar's current width in pixels
     * @param halfH  half the bar's height (thickness)
     */
    private static void drawWaveBar(Tessellator tess, float cx, float cy,
                                 float halfW, float halfH,
                                 int r, int g, int b, float alpha,
                                 float waveAmp, long time) {
        if (halfW < 0.5f || alpha <= 0f || halfH <= 0f) return;
        final int   SEGS  = 40;
        final int   aFull = Math.max(0, Math.min(255, (int)(alpha * 255)));
        final float taper = Math.min(halfW * 0.18f, 10f);   // taper zone near each tip
        final WorldRenderer buf = tess.getWorldRenderer();
        buf.begin(5, DefaultVertexFormats.POSITION_COLOR);   // 5 = GL_TRIANGLE_STRIP
        for (int i = 0; i <= SEGS; i++) {
            float xi       = cx - halfW + (float) i / SEGS * 2f * halfW;
            float edgeDist = halfW - Math.abs(xi - cx);     // dist from nearest tip
            float ef       = Math.min(1f, edgeDist / Math.max(taper, 0.001f));
            int   a        = (int)(aFull * ef);

            // Wave modulation
            float wave = 0f;
            if (waveAmp != 0f) {
                float phase = (float)i / SEGS * 6f + time * 0.015f;
                wave = (float)Math.sin(phase) * waveAmp;
            }
            float h = halfH * (1.0f + wave);

            buf.pos(xi, cy + h, 0).color(r, g, b, a).endVertex();
            buf.pos(xi, cy - h, 0).color(r, g, b, a).endVertex();
        }
        tess.draw();
    }

    /**
     * Draws a soft elliptical bloom centred at (bx, by) using GL_TRIANGLE_FAN.
     * The ellipse is half-height in Y so it reads as a horizontal lens flare.
     *
     * @param radius  horizontal radius in pixels
     */
    private static void drawBloom(Tessellator tess, float bx, float by,
                                   float radius, int r, int g, int b, float alpha) {
        if (radius < 0.5f || alpha <= 0f) return;
        final int   SEGS  = 14;
        final int   aFull = Math.max(0, Math.min(255, (int)(alpha * 255)));
        final WorldRenderer buf = tess.getWorldRenderer();
        buf.begin(6, DefaultVertexFormats.POSITION_COLOR);   // 6 = GL_TRIANGLE_FAN
        buf.pos(bx, by, 0).color(r, g, b, aFull).endVertex();
        for (int i = 0; i <= SEGS; i++) {
            float angle = (float)(i * 2.0 * Math.PI / SEGS);
            buf.pos(bx + (float) Math.cos(angle) * radius,
                    by + (float) Math.sin(angle) * radius * 0.5f, 0)
                    .color(r, g, b, 0).endVertex();
        }
        tess.draw();
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /** Fires a sound and resets the visual wave. */
    private void trigger(String wavFile) {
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
                    InputStream raw = TriggerSoundModule.class
                            .getResourceAsStream("/assets/minecraft/sceclient/sounds/" + filename);
                    if (raw == null) return;
                    try (BufferedInputStream bis = new BufferedInputStream(raw);
                         AudioInputStream audioIn = AudioSystem.getAudioInputStream(bis)) {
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
                } catch (Exception ignored) {}
                finally { soundPlaying = false; }
            }
        }, "sce-trigger-sound");
        t.setDaemon(true);
        t.start();
    }
}
