package me.ethan.sceclient.features.tacticalkill;

import me.ethan.sceclient.features.tacticalkill.animation.AnimationData;
import me.ethan.sceclient.features.tacticalkill.animation.AnimationParser;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/**
 * TacticalKillManager - Central controller for the Tactical Kill Animation system.
 * 
 * This class handles:
 * 1. Configuration state (enable/disable)
 * 2. Smart triggering (checking nearby players before activating)
 * 3. Animation state management (start/stop/cancel)
 * 4. Integration with kill events
 * 
 * Usage:
 * - Call onPlayerKill(Entity victim) when local player kills an entity
 * - Check isAnimationActive() in render hooks to suppress default player rendering
 * - Call cancelAnimation() to immediately stop the animation
 */
public class TacticalKillManager {
    
    // Singleton instance
    public static final TacticalKillManager INSTANCE = new TacticalKillManager();
    
    
    public static String currentAnimation = "Animation Kill";
    
    public static class ActiveAnim {
        public long startTime;
        public Entity victim;
        public String victimName;
        public float initialYaw;
        public double startX, startZ;
        public AnimationData data;
        public ResourceLocation gunTexture;
        public float duration;
    }

    private final java.util.Map<java.util.UUID, ActiveAnim> activeAnims = new java.util.concurrent.ConcurrentHashMap<>();

    // Animation state
    private boolean animationActive = false;
    private float animationTime = 0.0f;
    private long animationStartTime = 0L;
    private Entity lastVictim = null;
    private String lastVictimName = "";
    private float initialYaw = 0.0f;
    private int originalThirdPersonView = 0;
    
    // Cache dữ liệu Animation (Cho phép load song song nhiều loại JSON)
    private final java.util.Map<String, AnimationData> animCache = new java.util.concurrent.ConcurrentHashMap<>();
    private static ResourceLocation ANIMATION_RESOURCE = null;
    
    // Constants
    private static final float ANIMATION_DURATION = 3.0f;
    
    private TacticalKillManager() {
        // Load initial animation
        updateFromSelection();
    }
    
    /**
     * Updates the animation data based on the selected animation name.
     */
    public void updateFromSelection() {
        String selected = "Tactical Kill";
        try {
            if (me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKillMode != null) {
                int modeInt = -1;
                try { modeInt = me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKillMode.getInt(); } catch (Exception e) {}
                
                String modeStr = "";
                try {
                    Object obj = me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKillMode.getObject();
                    if (obj != null) modeStr = String.valueOf(obj);
                } catch (Exception e) {}
                
                if (modeStr.startsWith("[")) modeStr = ""; // Bỏ qua nếu là dạng List [Tactical Kill, Pistol Kill]
                
                if (modeInt == 1 || modeStr.equalsIgnoreCase("Pistol Kill") || modeStr.equals("1") || modeStr.equals("1.0") || modeStr.contains("Pistol")) {
                    selected = "Pistol Kill";
                }
            }
        } catch (Exception e) {
            System.err.println("[TacticalKill] Safe parse setting failed");
        }
        
        if (!selected.equals(currentAnimation) || !animCache.containsKey(selected)) {
            System.out.println("[TacticalKill] Mode changed to: " + selected + ". Reloading JSON...");
            currentAnimation = selected;
            getOrLoadAnimation(currentAnimation);
            
            // Gửi Packet thông báo thay đổi Mode cho các người chơi khác thông qua Proxy
            try {
                me.ethan.sceclient.utils.SceClientDetector.INSTANCE.sendAnnounce(Minecraft.getMinecraft());
            } catch (Exception e) {}
        }
    }
    
    /**
     * Fetch từ Cache, nếu chưa có thì load từ file JSON.
     */
    private AnimationData getOrLoadAnimation(String animName) {
        if (animCache.containsKey(animName)) return animCache.get(animName);
        
        try {
            String fileName = "tactical_kill.animation.json";
            ResourceLocation texture = new ResourceLocation("minecraft", "sceclient/textures/models/tactical_gun.png");
            
            if ("Pistol Kill".equals(animName)) {
                fileName = "pistol_kill.animation.json";
                // Khai báo rõ tên miền "minecraft" để game trỏ chuẩn xác vào thư mục assets/minecraft/
                texture = new ResourceLocation("minecraft", "sceclient/textures/models/pistol.png");
            }
            
            ANIMATION_RESOURCE = new ResourceLocation("sceclient/animations/" + fileName);
            TacticalKillRenderer.INSTANCE.setGunTexture(texture);
            System.out.println("[TacticalKill] Loading animation from: " + ANIMATION_RESOURCE);
            
            // Check if resource manager is available
            if (Minecraft.getMinecraft().getResourceManager() == null) {
                System.out.println("[TacticalKill] Resource manager is null!");
                return null;
            }
            
            // Try to get resource with detailed error
            net.minecraft.client.resources.IResource resource;
            try {
                resource = Minecraft.getMinecraft().getResourceManager().getResource(ANIMATION_RESOURCE);
            } catch (java.io.FileNotFoundException e) {
                System.out.println("[TacticalKill] Animation file not found: " + ANIMATION_RESOURCE);
                return null;
            } catch (Exception e) {
                System.out.println("[TacticalKill] Error getting resource: " + e.getClass().getName() + ": " + e.getMessage());
                return null;
            }
            
            if (resource == null) {
                System.out.println("[TacticalKill] Resource is null!");
                return null;
            }
            
            System.out.println("[TacticalKill] Resource found, parsing...");
            AnimationData newData = AnimationParser.parseAnimation(ANIMATION_RESOURCE);
            if (newData != null) {
                animCache.put(animName, newData);
                System.out.println("[TacticalKill] Animation loaded successfully: " + newData.getName());
                if (Minecraft.getMinecraft().thePlayer != null) {
                    Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("\u00a7a[SCE] DA NAP FILE JSON THANH CONG: \u00a7e" + animName));
                }
                return newData;
            } else {
                System.err.println("[TacticalKill] Animation parse failed! Retaining old animation.");
                if (Minecraft.getMinecraft().thePlayer != null) {
                    Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("\u00a7c[SCE] LOI: Parser JSON that bai! Van dung animation cu."));
                }
            }
        } catch (Exception e) {
            System.out.println("[TacticalKill] Failed to load animation: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }
    
    /**
     * Called when the local player kills an entity.
     * Implements Smart Trigger logic:
     * 1. Check if feature is enabled
     * 2. Scan 10-block radius for other players (excluding victim)
     * 3. If no other players found, start animation
     * 
     * @param victim The entity that was killed
     * @return true if animation was triggered
     */
    public boolean onPlayerKill(Entity victim, String victimName) {
        boolean enabled = me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKill != null && me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKill.getBoolean();
        if (!enabled) {
            System.out.println("[AnimationKill] Disabled, returning");
            return false;
        }
        
        // Đảm bảo victim là người chơi thật (tránh kích hoạt khi đập giường, phá block, hoặc kill quái)
        if (victim == null || !(victim instanceof net.minecraft.entity.player.EntityPlayer)) {
            System.out.println("[AnimationKill] Cancelled - victim is not a player or is null");
            return false;
        }
        
        // Không kích hoạt nếu địch đang rớt xuống void (Y < 0)
        if (victim.posY < 0) {
            System.out.println("[AnimationKill] Cancelled - victim in void");
            return false;
        }
        
        Minecraft mc = Minecraft.getMinecraft();

        // Chặn animation trong các chế độ Practice/Arena nếu chưa đập giường
        if (isPlayingPractice(mc) && !this.allowPracticeAnimation) {
            System.out.println("[TacticalKill] Cancelled - Practice mode and bed not broken");
            return false;
        }
        
        // Luôn kiểm tra xem setting animation có bị thay đổi không để update và load lại file JSON cho đúng
        updateFromSelection();

        if (!animCache.containsKey(currentAnimation)) {
            System.err.println("[TacticalKill] Animation data not loaded, cannot trigger");
            return false;
        }
        
        if (mc.thePlayer == null || mc.theWorld == null) {
            System.out.println("[TacticalKill] Player or World is null");
            return false;
        }
        
        // Smart Trigger: Kiểm tra xem có người chơi (địch) nào khác trong bán kính 20 blocks không
        boolean othersNearby = hasOtherPlayersNearby(mc, victim);
        System.out.println("[TacticalKill] Others nearby: " + othersNearby);
        
        if (othersNearby) {
            // Other players nearby - cancel animation trigger
            System.out.println("[TacticalKill] Cancelled - other players nearby");
            return false;
        }
        
        // No other players - safe to start animation
        System.out.println("[TacticalKill] Starting animation!");
        startAnimation(mc.thePlayer, victim, victimName, currentAnimation);
        return true;
    }
    
    /**
     * Kiểm tra xem có người chơi nào khác (còn sống) trong bán kính 20 block hay không
     */
    private boolean hasOtherPlayersNearby(Minecraft mc, Entity victim) {
        if (mc.theWorld == null || mc.thePlayer == null) return false;
        
        boolean isBedwars = isPlayingBedwars(mc);
        
        for (net.minecraft.entity.player.EntityPlayer player : mc.theWorld.playerEntities) {
            // Bỏ qua bản thân và nạn nhân hiện tại
            if (player == mc.thePlayer || player == victim) continue;
            
            // Bỏ qua những người chơi đã chết hoặc có máu <= 0
            if (player.isDead || player.getHealth() <= 0.0f) continue;
            
            // Nếu phát hiện có người chơi khác cách dưới 20 block -> Trả về true để hủy animation
            if (mc.thePlayer.getDistanceToEntity(player) <= 20.0f) {
                // Nếu là chế độ Bedwars và là đồng đội (nhận diện qua màu giáp da) -> bỏ qua
                if (isBedwars && isTeammate(mc.thePlayer, player)) {
                    continue;
                }
                return true;
            }
        }
        
        return false;
    }

    public boolean allowPracticeAnimation = false;

    public void onChatMessage(String msg) {
        if (msg == null) return;
        String lower = msg.toLowerCase();
        
        // Reset cờ khi bắt đầu hoặc kết thúc trận
        if (lower.contains("game starts") || lower.contains("match starting") 
            || lower.contains("starting in") || lower.contains("has joined (") 
            || lower.contains("click here to play") || lower.contains("winner") 
            || lower.contains("game over") || lower.contains("1st killer")) {
            allowPracticeAnimation = false;
        }
        
        // Cho phép animation nếu mình đập giường hoặc có Final Kill
        if (lower.contains("bed was destroyed") || lower.contains("bed has been destroyed") 
            || lower.contains("đã bị phá hủy") || lower.contains("đã bị đập")) {
            
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.getSession() != null) {
                String myName = mc.getSession().getUsername().toLowerCase();
                if (lower.contains("by " + myName) || lower.contains("bởi " + myName)) {
                    allowPracticeAnimation = true;
                }
            }
        } else if (lower.contains("final kill")) {
            allowPracticeAnimation = true;
        }
    }

    private boolean isPlayingPractice(Minecraft mc) {
        if (mc.theWorld == null || mc.theWorld.getScoreboard() == null) return false;
        net.minecraft.scoreboard.ScoreObjective objective = mc.theWorld.getScoreboard().getObjectiveInDisplaySlot(1);
        if (objective != null) {
            String title = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(objective.getDisplayName()).toLowerCase();
            return title.contains("practice") || title.contains("arena") || title.contains("bedfight") || title.contains("bridge") || title.contains("strike");
        }
        return false;
    }

    private boolean isPlayingBedwars(Minecraft mc) {
        if (mc.theWorld == null || mc.theWorld.getScoreboard() == null) return false;
        net.minecraft.scoreboard.ScoreObjective objective = mc.theWorld.getScoreboard().getObjectiveInDisplaySlot(1);
        if (objective != null) {
            String title = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(objective.getDisplayName()).toLowerCase();
            return title.contains("bed wars") || title.contains("bedwars");
        }
        return false;
    }

    private boolean isTeammate(net.minecraft.entity.player.EntityPlayer me, net.minecraft.entity.player.EntityPlayer other) {
        if (me.isOnSameTeam(other)) return true;
        
        // Kiểm tra màu giáp da đặc trưng của Bedwars (Ưu tiên Chestplate/Helmet trước)
        for (int i = 3; i >= 0; i--) {
            net.minecraft.item.ItemStack myArmor = me.inventory.armorInventory[i];
            net.minecraft.item.ItemStack otherArmor = other.inventory.armorInventory[i];
            
            if (myArmor != null && myArmor.getItem() instanceof net.minecraft.item.ItemArmor &&
                otherArmor != null && otherArmor.getItem() instanceof net.minecraft.item.ItemArmor) {
                net.minecraft.item.ItemArmor myItem = (net.minecraft.item.ItemArmor) myArmor.getItem();
                net.minecraft.item.ItemArmor otherItem = (net.minecraft.item.ItemArmor) otherArmor.getItem();
                
                if (myItem.getArmorMaterial() == net.minecraft.item.ItemArmor.ArmorMaterial.LEATHER &&
                    otherItem.getArmorMaterial() == net.minecraft.item.ItemArmor.ArmorMaterial.LEATHER) {
                    int myColor = myItem.getColor(myArmor);
                    int otherColor = otherItem.getColor(otherArmor);
                    // Loại trừ màu da mặc định chưa nhuộm (thường là 10511680)
                    if (myColor == otherColor && myColor != 10511680) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void startAnimation(net.minecraft.entity.player.EntityPlayer attacker, Entity victim, String victimName, String animName) {
        Minecraft mc = Minecraft.getMinecraft();
        
        ResourceLocation texture = new ResourceLocation("minecraft", "sceclient/textures/models/tactical_gun.png");
        float duration = 2.5f; // Tactical Kill dài 2.5 giây
        if ("Pistol Kill".equals(animName)) {
            texture = new ResourceLocation("minecraft", "sceclient/textures/models/pistol.png");
            duration = 3.3f; // Pistol Kill dài 3.3 giây
        }
        
        // Lấy data chuẩn cho từng người từ Cache
        AnimationData data = getOrLoadAnimation(animName);
        if (data == null) return;
        
        ActiveAnim anim = new ActiveAnim();
        anim.startTime = System.currentTimeMillis();
        anim.victim = victim;
        anim.victimName = victimName;
        anim.initialYaw = attacker.rotationYaw;
        anim.startX = attacker.posX;
        anim.startZ = attacker.posZ;
        anim.data = data;
        anim.gunTexture = texture;
        anim.duration = duration;
        
        activeAnims.put(attacker.getUniqueID(), anim);
        
        // Save original camera state and switch to third person
        if (attacker == mc.thePlayer) {
            this.originalThirdPersonView = mc.gameSettings.thirdPersonView;
            mc.gameSettings.thirdPersonView = 1; 
        }
        
        System.out.println("[TacticalKill] Animation started for " + attacker.getName());
    }
    
    /**
     * Triggered externally (e.g., from KillTracker) when a player kills another player.
     */
    public void triggerKillAnimation(net.minecraft.entity.player.EntityPlayer killer, net.minecraft.entity.player.EntityPlayer victim, String victimName) {
        Minecraft mc = Minecraft.getMinecraft();
        
        // If the killer is the local player, use the smart trigger logic
        if (killer != null && mc.thePlayer != null && killer.getUniqueID().equals(mc.thePlayer.getUniqueID())) {
            onPlayerKill(victim, victimName);
        } else if (killer != null) {
            // For other players, check if enabled and then just play it
            boolean enabled = me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKill != null && me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKill.getBoolean();
            // Nới lỏng điều kiện kiểm tra victim để đảm bảo animation được kích hoạt ngay cả khi victim đã bị server xóa
            if (!enabled) return;
            
            // Lấy ID Animation do người kia cài đặt được truyền tới thông qua SceClientDetector
            int enemyAnimMode = me.ethan.sceclient.utils.SceClientDetector.INSTANCE.getAnimMode(killer);
            String enemyAnim = (enemyAnimMode == 1) ? "Pistol Kill" : "Tactical Kill";
            
            // Tải vào cache nhưng không đè lên currentAnimation của bản thân
            AnimationData data = getOrLoadAnimation(enemyAnim);
            
            System.out.println("[TacticalKill] Triggering multiplayer animation for " + killer.getName() + " using " + enemyAnim);
            startAnimation(killer, victim, victimName, enemyAnim);
        }
    }

    /**
     * Ép chạy animation để test (Sử dụng chính người chơi làm hình nhân Victim)
     */
    public void testAnimation() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        
        updateFromSelection();
        if (animCache.containsKey(currentAnimation)) {
            System.out.println("[TacticalKill] Force testing animation: " + currentAnimation);
            startAnimation(mc.thePlayer, mc.thePlayer, "Test Dummy", currentAnimation);
        }
    }

    public void testToggleMode() {
        // Tính năng đổi Animation qua Keybind đã bị loại bỏ theo yêu cầu để tránh lỗi với GUI.
        if (Minecraft.getMinecraft().thePlayer != null) {
            Minecraft.getMinecraft().thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("\u00a7c[SCE] Phim tat nay da bi tat. Vui long an RShift mo Menu -> Cosmetics de doi Animation!"));
        }
    }

    public void cancelAnimation() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            cancelAnimation(mc.thePlayer.getUniqueID());
        }
    }

    /**
     * Cho phép huỷ Animation của bất kỳ ai (khi nhận Packet huỷ từ server/proxy)
     */
    public void cancelAnimation(java.util.UUID uuid) {
        ActiveAnim anim = activeAnims.remove(uuid);
        if (anim != null) {
            TacticalKillRenderer.INSTANCE.resetModel(); // Quan trọng: Tránh kẹt cho TẤT CẢ mọi người
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer != null && uuid.equals(mc.thePlayer.getUniqueID())) {
                mc.gameSettings.thirdPersonView = this.originalThirdPersonView;
            }
        }
    }
    
    public void tick() {
        long now = System.currentTimeMillis();
        java.util.Iterator<java.util.Map.Entry<java.util.UUID, ActiveAnim>> it = activeAnims.entrySet().iterator();
        while (it.hasNext()) {
            java.util.Map.Entry<java.util.UUID, ActiveAnim> entry = it.next();
            
            // [MỚI] Tự động huỷ Animation của BẤT KỲ AI nếu họ bị ăn damage, chết, hoặc chuyển chế độ khán giả
            boolean shouldCancel = false;
            if (Minecraft.getMinecraft().theWorld == null) {
                shouldCancel = true;
            } else {
                net.minecraft.entity.player.EntityPlayer attacker = Minecraft.getMinecraft().theWorld.getPlayerEntityByUUID(entry.getKey());
                if (attacker != null) {
                    // hurtTime > 0 nghĩa là người đó đang chớp đỏ (bị đánh)
                    if (attacker.isDead || attacker.getHealth() <= 0 || attacker.hurtTime > 0) {
                        shouldCancel = true;
                    } else {
                        // Huỷ Animation nếu người chơi bị trượt hoặc di chuyển ngang quá 0.22 block
                        double dX = attacker.posX - entry.getValue().startX;
                        double dZ = attacker.posZ - entry.getValue().startZ;
                        if (dX * dX + dZ * dZ > 0.05) {
                            shouldCancel = true;
                        }
                    }
                } else {
                    // Nếu entity bị render ra ngoài tầm nhìn (văng khỏi world) thì cũng huỷ luôn để tránh lỗi
                    shouldCancel = true;
                }
            }

            if (shouldCancel || (now - entry.getValue().startTime) > entry.getValue().duration * 1000) {
                // Trả camera về bình thường CHỈ cho local player
                if (Minecraft.getMinecraft().thePlayer != null && entry.getKey().equals(Minecraft.getMinecraft().thePlayer.getUniqueID())) {
                    Minecraft.getMinecraft().gameSettings.thirdPersonView = originalThirdPersonView;
                }
                // Cực kỳ quan trọng: Reset khớp xương model (chống kẹt tay/chân) cho BẤT KỲ ai kết thúc animation
                TacticalKillRenderer.INSTANCE.resetModel();
                it.remove();
            }
        }
    }

    public void updateModel(float partialTicks) {
        // Render logic moved directly inside TacticalKillRenderer to support multi-player
    }
    
    private void finishAnimation() {
        // Replaced by iterator inside tick()
    }
    
    // ==================== Getters / State Checkers ====================
    
    public ActiveAnim getActiveAnim(java.util.UUID uuid) {
        return activeAnims.get(uuid);
    }
    
    public boolean isAnimationActive() {
        if (Minecraft.getMinecraft().thePlayer == null) return false;
        return activeAnims.containsKey(Minecraft.getMinecraft().thePlayer.getUniqueID());
    }
    
    public boolean isAnimationActive(net.minecraft.entity.player.EntityPlayer player) {
        if (player == null) return false;
        return activeAnims.containsKey(player.getUniqueID());
    }
    
    public float getAnimationTime() {
        if (Minecraft.getMinecraft().thePlayer == null) return 0f;
        ActiveAnim anim = activeAnims.get(Minecraft.getMinecraft().thePlayer.getUniqueID());
        return anim != null ? (System.currentTimeMillis() - anim.startTime) / 1000.0f : 0f;
    }
    
    public float getSmoothCameraDistance() {
        if (!isAnimationActive()) return 4.0f; // 4.0 là khoảng cách mặc định của Minecraft
        
        // Tính thời gian thực để camera mượt (không phụ thuộc số FPS hay Tick)
        ActiveAnim anim = activeAnims.get(Minecraft.getMinecraft().thePlayer.getUniqueID());
        if (anim == null) return 4.0f;
        
        float realTime = (System.currentTimeMillis() - anim.startTime) / 1000.0f;
        float zoomDuration = 0.5f; // Thời gian zoom (0.5 giây)
        
        if (realTime < zoomDuration) {
            float t = realTime / zoomDuration;
            // Hàm Ease-out Cubic: zoom ra nhanh lúc đầu, chậm và mượt dần khi đến đích
            return 4.0f * (1.0f - (float)Math.pow(1.0f - t, 3));
        }
        return 4.0f;
    }
    
    /**
     * Reloads animation data from file. Call this if JSON is modified.
     */
    public void reloadAnimation() {
        updateFromSelection();
    }
}
