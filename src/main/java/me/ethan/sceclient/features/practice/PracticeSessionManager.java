package me.ethan.sceclient.features.practice;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.io.File;

/**
 * Holds all runtime state for a practice run.
 *
 * This manager is intentionally mode-agnostic: mode-specific map logic will be
 * layered on top of this class in later steps.
 */
public class PracticeSessionManager {
    private static final PracticeSessionManager INSTANCE = new PracticeSessionManager();
    public static PracticeSessionManager getInstance() { return INSTANCE; }

	private static final String EXIT_ITEM_NAME = "\u00a7cExit Practice";
	private static final int BRIDGE_FINISH_DISTANCE = 50; // Increased to 50 as per new dual-spawn logic
	private static final int BRIDGE_VOID_RESET_OFFSET = 4;

	private final Minecraft mc = Minecraft.getMinecraft();
	private final Set<Integer> virtualEntityIds = new LinkedHashSet<Integer>();
	private final Set<BlockPos> bridgePlacedBlocks = new HashSet<BlockPos>();
	private final Set<BlockPos> mapBlocks = new HashSet<BlockPos>();

	private boolean active;
	private PracticeModeType activeMode;
	private World sessionWorld;

	private ItemStack[] savedMainInventory;
	private ItemStack[] savedArmorInventory;
	private int savedCurrentSlot;

	private double savedX;
	private double savedY;
	private double savedZ;
	private float savedYaw;
	private float savedPitch;
	private net.minecraft.world.WorldSettings.GameType savedGameType;
	private double bridgeSpawnX;
	private double bridgeSpawnY;
	private double bridgeSpawnZ;
	private float bridgeSpawnYaw;
	private float bridgeSpawnPitch;
	private boolean bridgeTimerStarted;
	private long bridgeTimerStartMs;
	private long bridgeBestMs = -1L;
	
	private boolean pvpStarted;
	private int pvpScore;
	private int pvpTicks;
	private int pvpArenaX;
	private int pvpArenaZ;
	
	private boolean clutchFalling;
	private boolean clutchHasHit;
	private long clutchHitMs;
	private long clutchRetaliateTime; // New field for delayed NPC attack
    
    private boolean isEditMode = false;
    private final Set<BlockPos> templateBlocks = new HashSet<>();


	public boolean enter(PracticeModeType mode, int practiceY) {
		if (mode == null || this.mc.thePlayer == null || this.mc.theWorld == null) {
			return false;
		}

		if (this.active) {
			this.exit(true);
		}

		capturePlayerState();
		equipExitItem();
		teleportToPracticeY(practiceY);

		this.sessionWorld = this.mc.theWorld;
		this.activeMode = mode;
		this.active = true;
		
		if (this.mc.playerController != null) {
		    this.mc.playerController.setGameType(net.minecraft.world.WorldSettings.GameType.SURVIVAL);
		}

		if (mode == PracticeModeType.BRIDGE) {
			initBridgeMode();
		} else if (mode == PracticeModeType.PVP) {
			Minecraft.getMinecraft().thePlayer.setPositionAndUpdate(this.mc.thePlayer.posX, practiceY, this.mc.thePlayer.posZ);
			initPvPMode();
		} else if (mode == PracticeModeType.BLOCK_IN) {
			Minecraft.getMinecraft().thePlayer.setPositionAndUpdate(this.mc.thePlayer.posX, practiceY, this.mc.thePlayer.posZ);
			initBlockInMode();
		} else if (mode == PracticeModeType.CLUTCH) {
		    Minecraft.getMinecraft().thePlayer.setPositionAndUpdate(this.mc.thePlayer.posX, practiceY, this.mc.thePlayer.posZ);
		    initClutchMode();
		}

		return true;
	}

	public void tick() {
		if (!this.active) {
			return;
		}

		if (this.mc.thePlayer == null || this.mc.theWorld == null) {
			clearRuntimeOnly();
			return;
		}

		if (this.sessionWorld != null && this.mc.theWorld != this.sessionWorld) {
			clearRuntimeOnly();
			return;
		}

		ItemStack slotNine = this.mc.thePlayer.inventory.mainInventory[8];
		boolean shouldForceExitItem = true;
		if (this.activeMode == PracticeModeType.BLOCK_IN && this.mc.thePlayer.posY < 160.0D) {
		    shouldForceExitItem = false;
		} else if (this.activeMode == PracticeModeType.CLUTCH && this.mc.thePlayer.posY < 160.0D) {
		    shouldForceExitItem = false; // no exit item during clutch fall
		}

		if (shouldForceExitItem && !isExitItem(slotNine)) {
			this.mc.thePlayer.inventory.mainInventory[8] = createExitItem();
		}

		if (this.activeMode == PracticeModeType.BRIDGE) {
			tickBridgeMode();
		} else if (this.activeMode == PracticeModeType.PVP) {
			tickPvPMode();
		} else if (this.activeMode == PracticeModeType.BLOCK_IN) {
			tickBlockInMode();
		} else if (this.activeMode == PracticeModeType.CLUTCH) {
		    tickClutchMode();
		}
	}

	public void exit(boolean restorePlayerState) {
		if (!this.active) {
			return;
		}

		if (this.activeMode == PracticeModeType.PVP || this.activeMode == PracticeModeType.BLOCK_IN || this.activeMode == PracticeModeType.CLUTCH) {
			Minecraft.getMinecraft().theWorld.removeEntityFromWorld(-999);
		}

		if (restorePlayerState) {
			restorePlayerInventory();
			restorePlayerPosition();
		} else {
			// Even if we don't restore position, we must restore inventory
			restorePlayerInventory();
		}

		clearRuntimeOnly();
	}

	public boolean handleExitItemUse() {
		if (!this.active || this.mc.thePlayer == null) {
			return false;
		}

		if (!isExitItem(this.mc.thePlayer.getHeldItem())) {
			return false;
		}

		this.exit(true);
		return true;
	}

	public boolean handleModeRightClick() {
		if (!this.active || this.isEditMode) {
			return false;
		}

		if (this.activeMode == PracticeModeType.PVP) {
			return handlePvPRightClick();
		} else if (this.activeMode == PracticeModeType.BLOCK_IN) {
			return handleBlockInRightClick(this.mc.thePlayer.getHeldItem());
		} else if (this.activeMode == PracticeModeType.CLUTCH) {
		    return handleClutchRightClick(this.mc.thePlayer.getHeldItem());
		}

		return false;
	}

	public boolean handleLeftClick() {
		if (!this.active || this.isEditMode) {
			return false;
		}

		MovingObjectPosition hit = this.mc.objectMouseOver;
		if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
			BlockPos pos = hit.getBlockPos();
			if (this.activeMode == PracticeModeType.BRIDGE) {
			    if (this.templateBlocks.contains(pos)) {
			        return true;
			    }
			} else if (this.activeMode == PracticeModeType.BLOCK_IN || this.activeMode == PracticeModeType.CLUTCH) {
			    if (pos.getY() >= 160) {
			        return true;
			    }
			}
		}
		return false;
	}

	public boolean shouldCancelOutgoing(Packet packet) {
		return this.active && PracticePacketFilter.shouldCancel(packet);
	}

	public void registerVirtualEntity(int entityId) {
		this.virtualEntityIds.add(entityId);
	}

	public void unregisterVirtualEntity(int entityId) {
		this.virtualEntityIds.remove(entityId);
	}

	public boolean isVirtualEntity(int entityId) {
		return this.virtualEntityIds.contains(entityId);
	}

	public boolean isActive() {
		return this.active;
	}

	public boolean isDamageExpected() {
	    if (!this.active) return false;
	    
	    // In certain modes, damage from bots is expected
	    if (this.activeMode == PracticeModeType.PVP || this.activeMode == PracticeModeType.CLUTCH) {
	        net.minecraft.entity.Entity bot = this.mc.theWorld.getEntityByID(-999);
	        if (bot != null && this.mc.thePlayer != null) {
	            // If the practice bot is within 6 blocks, it's likely a practice hit
	            if (this.mc.thePlayer.getDistanceSqToEntity(bot) < 36.0D) {
	                return true;
	            }
	        }
	    }
	    return false;
	}

	public void registerPlacedBlock(BlockPos pos) {
	    if (this.active) {
            if (this.isEditMode) return;
	        this.bridgePlacedBlocks.add(pos);
	        if (this.activeMode == PracticeModeType.BRIDGE) {
	            startBridgeTimerIfNeeded();
	        }
	    }
	}

    public void registerBrokenBlock(BlockPos pos) {
        if (this.active) {
            this.bridgePlacedBlocks.remove(pos);
        }
    }

	public PracticeModeType getActiveMode() {
		return this.activeMode;
	}

	private void capturePlayerState() {
		EntityPlayerSP player = this.mc.thePlayer;

		this.savedMainInventory = new ItemStack[player.inventory.mainInventory.length];
		for (int i = 0; i < player.inventory.mainInventory.length; i++) {
			this.savedMainInventory[i] = copyStack(player.inventory.mainInventory[i]);
		}

		this.savedArmorInventory = new ItemStack[player.inventory.armorInventory.length];
		for (int i = 0; i < player.inventory.armorInventory.length; i++) {
			this.savedArmorInventory[i] = copyStack(player.inventory.armorInventory[i]);
		}

		this.savedCurrentSlot = player.inventory.currentItem;
		this.savedX = player.posX;
		this.savedY = player.posY;
		this.savedZ = player.posZ;
		this.savedYaw = player.rotationYaw;
		this.savedPitch = player.rotationPitch;
		
		if (this.mc.playerController != null) {
		    this.savedGameType = this.mc.playerController.getCurrentGameType();
		}
	}

	private void restorePlayerInventory() {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null || this.savedMainInventory == null || this.savedArmorInventory == null) {
			return;
		}

		for (int i = 0; i < player.inventory.mainInventory.length; i++) {
			player.inventory.mainInventory[i] = copyStack(this.savedMainInventory[i]);
		}

		for (int i = 0; i < player.inventory.armorInventory.length; i++) {
			player.inventory.armorInventory[i] = copyStack(this.savedArmorInventory[i]);
		}

		player.inventory.currentItem = Math.max(0, Math.min(8, this.savedCurrentSlot));
	}

	private void restorePlayerPosition() {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null) return;

		player.setPositionAndRotation(this.savedX, this.savedY, this.savedZ, this.savedYaw, this.savedPitch);
		player.motionX = 0.0D;
		player.motionY = 0.0D;
		player.motionZ = 0.0D;
		player.fallDistance = 0.0F;

		if (this.mc.playerController != null) {
		    if (this.savedGameType != null) {
		        this.mc.playerController.setGameType(this.savedGameType);
		    }
			this.mc.playerController.updateController();
		}
	}

	private void equipExitItem() {
		EntityPlayerSP player = this.mc.thePlayer;
		player.inventory.mainInventory[8] = createExitItem();
		player.inventory.currentItem = 8;

		if (this.mc.playerController != null) {
			this.mc.playerController.updateController();
		}
	}

	private ItemStack createExitItem() {
		ItemStack item = new ItemStack(Items.bed, 1);
		item.setStackDisplayName(EXIT_ITEM_NAME);
		return item;
	}

	private ItemStack createBridgeBlockStack() {
		return new ItemStack(Item.getItemFromBlock(Blocks.wool), 64, 3);
	}

	private boolean isExitItem(ItemStack stack) {
		return stack != null
			&& stack.getItem() == Items.bed
			&& stack.hasDisplayName()
			&& EXIT_ITEM_NAME.equals(stack.getDisplayName());
	}

	private void teleportToPracticeY(int practiceY) {
		EntityPlayerSP player = this.mc.thePlayer;
		double y = Math.max(160.0D, Math.min(300.0D, practiceY));

		player.setPositionAndRotation(player.posX, y, player.posZ, player.rotationYaw, player.rotationPitch);
		player.motionX = 0.0D;
		player.motionY = 0.0D;
		player.motionZ = 0.0D;
		player.fallDistance = 0.0F;
	}

	private void removeVirtualEntities() {
		if (this.mc.theWorld != null) {
			for (Integer entityId : this.virtualEntityIds) {
				this.mc.theWorld.removeEntityFromWorld(entityId.intValue());
			}
		}

		this.virtualEntityIds.clear();
	}

	private void clearRuntimeOnly() {
		clearBridgeRuntime();
		removeVirtualEntities();

		this.active = false;
		this.activeMode = null;
		this.sessionWorld = null;
		this.savedMainInventory = null;
		this.savedArmorInventory = null;
		this.savedCurrentSlot = 0;
		this.savedGameType = null;
	}

	private void initBridgeMode() {
		EntityPlayerSP player = this.mc.thePlayer;

		if (player == null) {
			return;
		}

		this.bridgeSpawnX = Math.floor(player.posX) + 0.5D;
		this.bridgeSpawnY = Math.floor(player.posY);
		this.bridgeSpawnZ = Math.floor(player.posZ) + 0.5D;
		this.bridgeSpawnYaw = 0.0F;
		this.bridgeSpawnPitch = 0.0F;
		this.bridgeTimerStarted = false;
		this.bridgeTimerStartMs = 0L;
		this.bridgePlacedBlocks.clear();
		this.mapBlocks.clear();
		this.templateBlocks.clear();

        // DESTRUCTION: Clear any old island blocks from previous sessions
        clearBridgeBlocks();

		// Load and Paste Template Twice
		PracticeMapTemplate template = getTemplate("bridge_island");
		if (template != null) {
			BlockPos spawnPos = new BlockPos(this.bridgeSpawnX, this.bridgeSpawnY - 1, this.bridgeSpawnZ);
			template.paste(this.mc.theWorld, spawnPos);
			
			// Second island at finish distance - FLIPPED 180 DEGREES
			BlockPos targetPos = spawnPos.add(0, 0, BRIDGE_FINISH_DISTANCE);
			template.pasteRotated180(this.mc.theWorld, targetPos);
			
			// Track all template positions for smart clearing later
			for (PracticeMapTemplate.RelativeBlock rb : template.getBlocks()) {
				this.templateBlocks.add(spawnPos.add(rb.x, rb.y, rb.z));
				this.templateBlocks.add(targetPos.add(-rb.x, rb.y, -rb.z));
			}
		}

		player.setPositionAndRotation(this.bridgeSpawnX, this.bridgeSpawnY, this.bridgeSpawnZ, this.bridgeSpawnYaw, this.bridgeSpawnPitch);

		player.inventory.mainInventory[0] = createBridgeBlockStack();
		player.inventory.currentItem = 0;

		if (this.mc.playerController != null) {
			this.mc.playerController.updateController();
		}

		announce("\u00a7aBridge: right-click to place blocks, reach far island, void = reset.");
	}

	private boolean handleBridgeRightClick() {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null || this.mc.theWorld == null) {
			return false;
		}

		ItemStack held = player.getHeldItem();
		if (held == null || !(held.getItem() instanceof ItemBlock)) {
			return false;
		}

		MovingObjectPosition hit = this.mc.objectMouseOver;
		if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || hit.getBlockPos() == null || hit.sideHit == null) {
			return false;
		}

		BlockPos placePos = hit.getBlockPos().offset(hit.sideHit);
		if (!this.mc.theWorld.isAirBlock(placePos)) {
			return false;
		}

		ItemBlock itemBlock = (ItemBlock) held.getItem();
		net.minecraft.block.state.IBlockState state = itemBlock.getBlock().getStateFromMeta(held.getMetadata());
		net.minecraft.util.AxisAlignedBB aabb = state.getBlock().getCollisionBoundingBox(this.mc.theWorld, placePos, state);
		if (aabb != null && !this.mc.theWorld.checkNoEntityCollision(aabb, null)) {
			return false;
		}

		this.mc.theWorld.setBlockState(placePos, state, 3);
		this.bridgePlacedBlocks.add(placePos);

		player.swingItem();
		if (itemBlock.getBlock().stepSound != null) {
			this.mc.theWorld.playSoundEffect(
				placePos.getX() + 0.5D, placePos.getY() + 0.5D, placePos.getZ() + 0.5D,
				itemBlock.getBlock().stepSound.getPlaceSound(),
				(itemBlock.getBlock().stepSound.getVolume() + 1.0F) / 2.0F,
				itemBlock.getBlock().stepSound.getFrequency() * 0.8F
			);
		}

		if (!player.capabilities.isCreativeMode) {
			held.stackSize--;
			if (held.stackSize <= 0) {
				player.inventory.mainInventory[player.inventory.currentItem] = null;
			}
		}

		startBridgeTimerIfNeeded();
		return true;
	}

	private void startBridgeTimerIfNeeded() {
		if (!this.bridgeTimerStarted) {
			this.bridgeTimerStarted = true;
			this.bridgeTimerStartMs = System.currentTimeMillis();
			announce("\u00a7bBridge timer started.");
		}
	}

	private void tickBridgeMode() {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null) {
			return;
		}

		if (this.isEditMode) return;

		if (player.posY < this.bridgeSpawnY - BRIDGE_VOID_RESET_OFFSET) {
			resetBridgeRun("\u00a7eVoid reset.");
			return;
		}

		if (this.bridgeTimerStarted) {
			showBridgeTimer();

			// Smart Finish: Trigger ONLY when stepping on an actual template block of the target island
			double targetZ = this.bridgeSpawnZ + BRIDGE_FINISH_DISTANCE;
            BlockPos blockBelow = new BlockPos(player.posX, player.posY - 0.1D, player.posZ);
            boolean standingOnTemplate = this.templateBlocks.contains(blockBelow);
            boolean nearTargetArea = Math.abs(player.posZ - targetZ) < 15.0D;
            
			if (player.onGround && standingOnTemplate && nearTargetArea) {
				long elapsed = System.currentTimeMillis() - this.bridgeTimerStartMs;
				String timeStr = formatMillis(elapsed);
				if (this.bridgeBestMs < 0L || elapsed < this.bridgeBestMs) {
					this.bridgeBestMs = elapsed;
					this.mc.ingameGUI.displayTitle("\u00a7a" + timeStr, "\u00a77Kỷ lục mới!", 5, 20, 5);
				} else {
					this.mc.ingameGUI.displayTitle("\u00a7c" + timeStr, "\u00a77Kỷ lục: " + formatMillis(this.bridgeBestMs), 5, 20, 5);
				}

				this.mc.theWorld.playSoundEffect(player.posX, player.posY, player.posZ, "random.levelup", 1.0F, 1.0F);

				// When finishing successfully, just reset the run state, don't delete islands
                resetBridgeRun(null);
			}
		}
	}

	private void resetBridgeRun(String reason) {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null) {
			return;
		}

        // Clear player wool blocks
		for (BlockPos pos : this.bridgePlacedBlocks) {
			this.mc.theWorld.setBlockToAir(pos);
		}
        this.bridgePlacedBlocks.clear();

        // Teleport back to spawn
		player.setPositionAndRotation(this.bridgeSpawnX, this.bridgeSpawnY, this.bridgeSpawnZ, this.bridgeSpawnYaw, this.bridgeSpawnPitch);
		player.motionX = 0.0D;
		player.motionY = 0.0D;
		player.motionZ = 0.0D;
		player.fallDistance = 0.0F;

		player.inventory.mainInventory[0] = createBridgeBlockStack();
		player.inventory.currentItem = 0;

		this.bridgeTimerStarted = false;
		this.bridgeTimerStartMs = 0L;

        // Restore any broken template blocks (Smart Reset)
        PracticeMapTemplate template = getTemplate("bridge_island");
        if (template != null) {
            BlockPos spawnPos = new BlockPos(this.bridgeSpawnX, this.bridgeSpawnY - 1, this.bridgeSpawnZ);
            BlockPos targetPos = spawnPos.add(0, 0, BRIDGE_FINISH_DISTANCE);
            
            // Just re-paste to ensure everything is perfect
            template.paste(this.mc.theWorld, spawnPos);
            template.pasteRotated180(this.mc.theWorld, targetPos);
        }

		if (this.mc.playerController != null) {
			this.mc.playerController.updateController();
		}

		if (reason != null && !reason.isEmpty()) {
			announce(reason);
		}
	}

	private void showBridgeTimer() {
		if (this.mc.ingameGUI == null || !this.bridgeTimerStarted) {
			return;
		}

		long elapsed = System.currentTimeMillis() - this.bridgeTimerStartMs;
		String best = this.bridgeBestMs < 0L ? "--.--" : formatMillis(this.bridgeBestMs);
		this.mc.ingameGUI.setRecordPlaying("Bridge " + formatMillis(elapsed) + " | Best " + best, false);
	}

	private String formatMillis(long ms) {
		return String.format("%.2fs", ms / 1000.0D);
	}

	private void clearBridgeBlocks() {
		if (this.mc.theWorld != null) {
            // Clear player-placed blocks
			for (BlockPos pos : this.bridgePlacedBlocks) {
				this.mc.theWorld.setBlockToAir(pos);
			}
            
            // Clear old template blocks
            for (BlockPos pos : this.templateBlocks) {
                this.mc.theWorld.setBlockToAir(pos);
            }
		}

		this.bridgePlacedBlocks.clear();
        this.templateBlocks.clear();
	}

	private void clearBridgeRuntime() {
		clearBridgeBlocks();
		
		if (this.mc.theWorld != null) {
			for (BlockPos pos : this.mapBlocks) {
				this.mc.theWorld.setBlockToAir(pos);
			}
		}
		this.mapBlocks.clear();

		this.bridgeTimerStarted = false;
		this.bridgeTimerStartMs = 0L;
		this.bridgeSpawnX = 0.0D;
		this.bridgeSpawnY = 0.0D;
		this.bridgeSpawnZ = 0.0D;
		this.bridgeSpawnYaw = 0.0F;
		this.bridgeSpawnPitch = 0.0F;
	}

	private void announce(String text) {
		if (this.mc.thePlayer != null) {
			this.mc.thePlayer.addChatMessage(new ChatComponentText("\u00a7b[Practice] " + text));
		}
	}

	private ItemStack copyStack(ItemStack stack) {
		return stack == null ? null : stack.copy();
	}

	public void startPvPMode() {
		if (this.active || this.mc.thePlayer == null || this.mc.theWorld == null) {
			return;
		}

		capturePlayerState();
		clearRuntimeOnly();

		this.active = true;
		this.activeMode = PracticeModeType.PVP;
		this.sessionWorld = this.mc.theWorld;

		teleportToPracticeY(250);
		initPvPMode();
		equipExitItem();
	}

	private void initPvPMode() {
		EntityPlayerSP player = this.mc.thePlayer;

		int sx = (int) Math.floor(player.posX);
		int sy = (int) Math.floor(player.posY) - 1;
		int sz = (int) Math.floor(player.posZ);

		this.pvpArenaX = sx;
		this.pvpArenaZ = sz;

		this.pvpStarted = false;
		this.pvpScore = 0;

		// Arena: 20x20 platform with high walls
		for (int x = -10; x <= 10; x++) {
			for (int z = -10; z <= 10; z++) {
				BlockPos pos = new BlockPos(sx + x, sy, sz + z);
				this.mc.theWorld.setBlockState(pos, Blocks.stained_glass.getStateFromMeta(14), 3);
				this.mapBlocks.add(pos);
				
				if (x == -10 || x == 10 || z == -10 || z == 10) {
					// Build high walls (height 3)
					for (int h = 1; h <= 3; h++) {
						BlockPos border = new BlockPos(sx + x, sy + h, sz + z);
						this.mc.theWorld.setBlockState(border, Blocks.stained_glass.getStateFromMeta(14), 3);
						this.mapBlocks.add(border);
					}
				}
			}
		}

		player.setPositionAndRotation(sx + 0.5D, sy + 1.0D, sz + 0.5D, 0.0F, 0.0F);

		givePvPStartItems();

		this.mc.theWorld.removeEntityFromWorld(-999);

		if (this.mc.playerController != null) {
			this.mc.playerController.updateController();
		}
	}

	private void givePvPStartItems() {
		EntityPlayerSP player = this.mc.thePlayer;
		
		for (int i = 0; i < 9; i++) {
			if (i != 8) { // Skip exit bed
				player.inventory.mainInventory[i] = null;
			}
		}
		
		ItemStack startDye = new ItemStack(Items.dye, 1, 2); // Green Dye
		startDye.setStackDisplayName("\u00a7aStart");
		player.inventory.mainInventory[0] = startDye;
		
		player.inventory.currentItem = 0;
	}

	private boolean handlePvPRightClick() {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null) return false;
		ItemStack held = player.getHeldItem();
		if (held != null && held.getItem() == Items.dye && held.getMetadata() == 2 && "\u00a7aStart".equals(held.getDisplayName())) {
			this.pvpStarted = true;
			this.pvpScore = 0;
			this.pvpTicks = 0;
			
			player.inventory.mainInventory[0] = new ItemStack(Items.wooden_sword);
			this.mc.ingameGUI.displayTitle("\u00a7aSTART!", "", 5, 20, 5);
			
			spawnPvPBot();
			return true;
		}
		return false;
	}

	private void spawnPvPBot() {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null || this.mc.theWorld == null) return;

		this.mc.theWorld.removeEntityFromWorld(-999);


		// Spawn in a 140-degree cone IN FRONT of the player
		double yawRad = Math.toRadians(-player.rotationYaw + 90.0F); // Convert MC yaw to math rads
		double maxDeviation = Math.toRadians(70.0); // +/- 70 degrees from straight forward
		double angle = yawRad + (this.mc.theWorld.rand.nextDouble() * 2.0 * maxDeviation) - maxDeviation;
		
		double distance = 8.0D; // 8 blocks away gives them ~1.2s to react
		
		double bx = player.posX + Math.cos(angle) * distance;
		double bz = player.posZ + Math.sin(angle) * distance;

		// Keep bot strictly inside the 20x20 arena (-9 to 9 from arena center)
		bx = Math.max(this.pvpArenaX - 8.5D, Math.min(this.pvpArenaX + 8.5D, bx));
		bz = Math.max(this.pvpArenaZ - 8.5D, Math.min(this.pvpArenaZ + 8.5D, bz));

		EntityPracticeBot bot = new EntityPracticeBot(this.mc.theWorld);
		bot.setLocationAndAngles(bx, 250.0D, bz, 0.0F, 0.0F);
		bot.setEntityId(-999);
		
		this.mc.theWorld.addEntityToWorld(-999, bot);
	}

	private void tickPvPMode() {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null) {
			return;
		}

		if (player.posY < 250.0D - BRIDGE_VOID_RESET_OFFSET) {
			player.setHealth(0.0F); // Void death
		}

		if (player.getHealth() <= 0.0F) {
		    this.mc.theWorld.removeEntityFromWorld(-999);
		    this.pvpStarted = false;
			this.mc.ingameGUI.displayTitle("\u00a7cBạn đã thua!", "\u00a77Điểm số: " + this.pvpScore, 5, 40, 5);
			teleportToPracticeY(250);
			int sx = (int) Math.floor(player.posX);
			int sz = (int) Math.floor(player.posZ);
			player.setPositionAndRotation(sx + 0.5D, 250.0D, sz + 0.5D, 0.0F, 0.0F);
			givePvPStartItems();
			player.setHealth(20.0F);
			player.isDead = false;
			player.deathTime = 0;
			player.extinguish();
			
			if (this.mc.currentScreen instanceof net.minecraft.client.gui.GuiGameOver) {
				this.mc.displayGuiScreen((net.minecraft.client.gui.GuiScreen) null);
			}
			return;
		}

		if (!this.pvpStarted) return;

		net.minecraft.entity.Entity bot = this.mc.theWorld.getEntityByID(-999);
		if (bot == null || bot.isDead) { // Assuming attackEntityFrom killed it or it is somehow dead
			this.pvpScore++;
			this.mc.theWorld.playSoundEffect(player.posX, player.posY, player.posZ, "random.pop", 1.0F, 1.0F);
			spawnPvPBot(); // Spawn new bot
			return;
		}

		// Check if bot touched player
		double dx = player.posX - bot.posX;
		double dy = player.posY - bot.posY;
		double dz = player.posZ - bot.posZ;
		double distSq = dx * dx + dy * dy + dz * dz;

		if (distSq <= 2.25D && this.pvpTicks > 20) { // 1.5 blocks collision radius, 1 sec immunity
			this.mc.ingameGUI.displayTitle("\u00a7cYou Died!", "\u00a77Score: " + this.pvpScore, 5, 40, 5);
			player.setPositionAndRotation(this.pvpArenaX + 0.5D, 250.0D, this.pvpArenaZ + 0.5D, 0.0F, 0.0F);
			givePvPStartItems();
			
			this.pvpStarted = false;
			this.mc.theWorld.removeEntityFromWorld(-999);
		}
		
		this.pvpTicks++;
	}

	private void initBlockInMode() {
		EntityPlayerSP player = this.mc.thePlayer;

		int sx = (int) Math.floor(player.posX);
		int sz = (int) Math.floor(player.posZ);

		this.pvpArenaX = sx;
		this.pvpArenaZ = sz;
		this.pvpStarted = false;
		this.pvpScore = 0;
		this.pvpTicks = 0;
		
		this.bridgeTimerStarted = false;
		this.bridgeTimerStartMs = 0L;

		// Build the bed defense
		restoreBlockInBox();

		// Platform above the bed (use solid glass) at Y = 160
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				BlockPos panePos = new BlockPos(sx + x, 160, sz + z);
				this.mc.theWorld.setBlockState(panePos, Blocks.stained_glass.getStateFromMeta(0), 3);
				this.mapBlocks.add(panePos);
			}
		}

		player.setPositionAndRotation(sx + 0.5D, 161.0D, sz + 0.5D, 0.0F, 0.0F);
		
		giveBlockInStartItems();
		this.mc.theWorld.removeEntityFromWorld(-999);
		if (this.mc.playerController != null) {
			this.mc.playerController.updateController();
		}
	}

	private void giveBlockInStartItems() {
		EntityPlayerSP player = this.mc.thePlayer;
		for (int i = 0; i < 9; i++) {
			if (i != 8) player.inventory.mainInventory[i] = null;
		}

		ItemStack startItem = new ItemStack(Items.dye, 1, 2); // Green Dye
		startItem.setStackDisplayName("\u00a7aStart");
		player.inventory.mainInventory[0] = startItem;
		
		player.inventory.currentItem = 0;
	}

	public boolean handleBlockInRightClick(ItemStack held) {
		if (held != null && held.getItem() == Items.dye) {
		    if (held.getMetadata() == 1 && "\u00a7cReset".equals(held.getDisplayName())) {
		        resetBlockInMode();
		        return true;
		    } else if (held.getMetadata() == 2 && "\u00a7aStart".equals(held.getDisplayName())) {
		        startBlockInDrop();
		        return true;
		    }
		}
		
		return handleBridgeRightClick();
	}
	
	private void startBlockInDrop() {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos panePos = new BlockPos(this.pvpArenaX + x, 160, this.pvpArenaZ + z);
                this.mc.theWorld.setBlockToAir(panePos);
            }
        }
        EntityPlayerSP player = this.mc.thePlayer;
        player.inventory.mainInventory[0] = new ItemStack(Items.wooden_sword);
		player.inventory.mainInventory[1] = new ItemStack(Blocks.wool, 64, 0);
		player.inventory.mainInventory[2] = new ItemStack(Items.shears);
		
		ItemStack pickaxe = new ItemStack(Items.wooden_pickaxe);
		pickaxe.addEnchantment(net.minecraft.enchantment.Enchantment.efficiency, 1);
		player.inventory.mainInventory[3] = pickaxe;
		
		ItemStack axe = new ItemStack(Items.wooden_axe);
		axe.addEnchantment(net.minecraft.enchantment.Enchantment.efficiency, 1);
		player.inventory.mainInventory[4] = axe;
		
		ItemStack resetItem = new ItemStack(Items.dye, 1, 1);
		resetItem.setStackDisplayName("\u00a7cReset");
		player.inventory.mainInventory[8] = resetItem;
	}
	
	private void resetBlockInMode() {
	    EntityPlayerSP player = this.mc.thePlayer;
	    this.pvpStarted = false;
		this.bridgeTimerStarted = false;
		
		clearBridgeBlocks(); // Clear user placed blocks
		restoreBlockInBox(); // Regen defense
		
		// Regen platform (use solid glass)
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				BlockPos panePos = new BlockPos(this.pvpArenaX + x, 160, this.pvpArenaZ + z);
				this.mc.theWorld.setBlockState(panePos, Blocks.stained_glass.getStateFromMeta(0), 3);
			}
		}
		
		player.setPositionAndRotation(this.pvpArenaX + 0.5D, 161.0D, this.pvpArenaZ + 0.5D, 0.0F, 0.0F);
		player.motionX = 0.0D;
		player.motionY = 0.0D;
		player.motionZ = 0.0D;
		player.fallDistance = 0.0F;
		giveBlockInStartItems();
		equipExitItem();
	}

	private void tickBlockInMode() {
		EntityPlayerSP player = this.mc.thePlayer;
		if (player == null) return;

		if (player.posY < 140.0D) {
		    resetBlockInMode();
			return;
		}
		
		player.setHealth(20.0F); // No fall damage locally
		
		BlockPos bedFoot = new BlockPos(this.pvpArenaX, 150, this.pvpArenaZ);
		BlockPos bedHead = new BlockPos(this.pvpArenaX, 150, this.pvpArenaZ + 1);
		
		if (this.bridgeTimerStarted) {
		    if (this.mc.theWorld.isAirBlock(bedFoot) || this.mc.theWorld.isAirBlock(bedHead)) {
		        // Bed Broken!
		        long elapsed = System.currentTimeMillis() - this.bridgeTimerStartMs;
				String timeStr = formatMillis(elapsed);
				if (this.bridgeBestMs < 0L || elapsed < this.bridgeBestMs) {
					this.bridgeBestMs = elapsed;
					this.mc.ingameGUI.displayTitle("\u00a7a" + timeStr, "\u00a77New Best!", 5, 40, 5);
				} else {
					this.mc.ingameGUI.displayTitle("\u00a7c" + timeStr, "\u00a77Best: " + formatMillis(this.bridgeBestMs), 5, 40, 5);
				}
				this.mc.theWorld.playSoundEffect(player.posX, player.posY, player.posZ, "random.levelup", 1.0F, 1.0F);
				
				resetBlockInMode();
				return;
		    }
		}

		// Timer logic
		if (!this.bridgeTimerStarted && player.posY < 160.0D && player.posY > 148.0D && player.onGround) {
		    this.bridgeTimerStarted = true;
			this.bridgeTimerStartMs = System.currentTimeMillis();
		}
		
		if (this.bridgeTimerStarted) {
		    showBridgeTimer();
		}
	}

	private void restoreBlockInBox() {
	    int sx = this.pvpArenaX;
	    int sz = this.pvpArenaZ;
	    int sy = 150;
	    
	    // Island Floor Platform
	    for (int x = -5; x <= 5; x++) {
	        for (int z = -5; z <= 6; z++) {
	            BlockPos floorPos = new BlockPos(sx + x, sy - 1, sz + z);
	            this.mc.theWorld.setBlockState(floorPos, Blocks.sandstone.getDefaultState(), 3);
	            this.mapBlocks.add(floorPos);
	        }
	    }
	    
	    // Bed at (0, 0, 0) and (0, 0, 1) relative to center
	    BlockPos bedFoot = new BlockPos(sx, sy, sz);
	    BlockPos bedHead = new BlockPos(sx, sy, sz + 1);
	    
	    this.mc.theWorld.setBlockState(bedFoot, Blocks.bed.getStateFromMeta(0), 3); // Foot
	    this.mc.theWorld.setBlockState(bedHead, Blocks.bed.getStateFromMeta(8), 3); // Head
	    this.mapBlocks.add(bedFoot);
	    this.mapBlocks.add(bedHead);
	    
	    // Layer 1: Wood (Radius 1 around bed)
	    buildDefenseLayer(sx, sy, sz, 1, Blocks.planks, 0);
	    
	    // Layer 2: Glass (Radius 2)
	    buildDefenseLayer(sx, sy, sz, 2, Blocks.glass, 0);
	    
	    // Layer 3: Endstone (Radius 3)
	    buildDefenseLayer(sx, sy, sz, 3, Blocks.end_stone, 0);
	    
	    // Layer 4: Wool (Radius 4)
	    buildDefenseLayer(sx, sy, sz, 4, Blocks.wool, 0); // White Wool
    }
    
    private void buildDefenseLayer(int cx, int cy, int cz, int radius, net.minecraft.block.Block block, int meta) {
        for (int x = -radius; x <= radius; x++) {
            for (int y = 0; y <= radius; y++) { // Cover top only
                for (int z = -radius; z <= radius + 1; z++) {
                    // Manhattan distance
                    int dFoot = Math.abs(x) + Math.abs(y) + Math.abs(z);
                    int dHead = Math.abs(x) + Math.abs(y) + Math.abs(z - 1);
                    int dist = Math.min(dFoot, dHead);
                    
                    if (dist == radius) {
                        BlockPos pos = new BlockPos(cx + x, cy + y, cz + z);
                        if (this.mc.theWorld.isAirBlock(pos)) {
                            this.mc.theWorld.setBlockState(pos, block.getStateFromMeta(meta), 3);
                            this.mapBlocks.add(pos);
                        }
                    }
                }
            }
        }
    }
    
    private void initClutchMode() {
        EntityPlayerSP player = this.mc.thePlayer;
		int sx = (int) Math.floor(player.posX);
		int sz = (int) Math.floor(player.posZ);

		this.pvpArenaX = sx;
		this.pvpArenaZ = sz;
		
		this.bridgeTimerStarted = false;
		this.clutchFalling = false;
		this.clutchHasHit = false;
		this.clutchHitMs = 0L;
		this.clutchRetaliateTime = 0L;
		
		restoreClutchArena();
		giveClutchStartItems();
		spawnClutchBot();
		
		// Place player on platform facing NPC
		player.setPositionAndRotation(sx + 0.5D, 151.0D, sz - 2.5D, 180.0F, 0.0F);
		player.motionX = 0; player.motionY = 0; player.motionZ = 0;
    }
    
    private void giveClutchStartItems() {
        EntityPlayerSP player = this.mc.thePlayer;
		for (int i = 0; i < 9; i++) {
			if (i != 8) player.inventory.mainInventory[i] = null;
		}

		// Slot 0: Knockback stick to hit NPC and trigger launch
		ItemStack kbStick = new ItemStack(Items.stick);
		kbStick.setStackDisplayName("\u00a7cKnockback");
		net.minecraft.enchantment.EnchantmentHelper.setEnchantments(
		    new java.util.HashMap<Integer, Integer>() {{ put(net.minecraft.enchantment.Enchantment.knockback.effectId, 2); }},
		    kbStick
		);
		player.inventory.mainInventory[0] = kbStick;
		
		// Slot 1: Wool to clutch with
		player.inventory.mainInventory[1] = new ItemStack(Blocks.wool, 64, 0);
	}
    
    private void restoreClutchArena() {
        int sx = this.pvpArenaX;
	    int sz = this.pvpArenaZ;
	    int sy = 150;
	    
        // Clear old blocks first
        for (BlockPos pos : this.mapBlocks) {
            this.mc.theWorld.setBlockToAir(pos);
        }
        this.mapBlocks.clear();

        // Restore from template
        PracticeMapTemplate template = getTemplate("clutch_island");
        if (template != null) {
            BlockPos arenaPos = new BlockPos(sx, sy, sz);
            template.paste(this.mc.theWorld, arenaPos);
            for (PracticeMapTemplate.RelativeBlock rb : template.getBlocks()) {
                this.mapBlocks.add(arenaPos.add(rb.x, rb.y, rb.z));
            }
        }
    }
    
    private void spawnClutchBot() {
        int sx = this.pvpArenaX;
        int sz = this.pvpArenaZ;
        this.mc.theWorld.removeEntityFromWorld(-999);
        
        // Use Template to generate Arena
        PracticeMapTemplate template = getTemplate("clutch_island");
        if (template != null) {
            BlockPos arenaPos = new BlockPos(sx, 150, sz);
            template.paste(this.mc.theWorld, arenaPos);
            this.templateBlocks.clear();
            for (PracticeMapTemplate.RelativeBlock rb : template.getBlocks()) {
                this.templateBlocks.add(arenaPos.add(rb.x, rb.y, rb.z));
            }
        }

        EntityPracticeBot bot = new EntityPracticeBot(this.mc.theWorld);
        // NPC stands at updated position
        bot.setLocationAndAngles(sx + 0.5D, 151.0D, sz - 4.5D, 0.0F, 0.0F);
        bot.setCurrentItemOrArmor(0, new ItemStack(Items.stick));
        bot.setStationary(true);
        bot.setEntityId(-999);
        this.mc.theWorld.addEntityToWorld(-999, bot);
    }
    
    public boolean handleClutchRightClick(ItemStack held) {
		return handleBridgeRightClick();
	}
	
	/**
	 * Called when player left-clicks/attacks the NPC in Clutch mode.
	 * The NPC retaliates with a strong knockback.
	 */
	public void handleClutchPlayerAttack(int entityId) {
	    if (!this.active || this.activeMode != PracticeModeType.CLUTCH || this.isEditMode) return;
	    if (entityId != -999) return;
	    if (this.clutchHasHit) return; // Already mid-air, ignore until reset
	    
	    EntityPlayerSP player = this.mc.thePlayer;
	    if (player == null) return;
	    
	    // NPC retaliates immediately
	    net.minecraft.entity.Entity bot = this.mc.theWorld.getEntityByID(-999);
	    if (bot instanceof EntityPracticeBot) {
	        EntityPracticeBot practiceBot = (EntityPracticeBot) bot;
	        practiceBot.handleStatusUpdate((byte) 2); // Red hurt tint
	        practiceBot.swingItem(); // Swing animation
	        this.mc.theWorld.playSoundEffect(bot.posX, bot.posY, bot.posZ, "game.player.hurt", 1.0F, 1.0F);
	    }
	    
	    // Set delay for actual knockback (500ms)
	    this.clutchRetaliateTime = System.currentTimeMillis() + 500L;
	    this.clutchHasHit = true;
	    this.clutchHitMs = System.currentTimeMillis();
	    // Removed automatic slot switch to slot 1
	}
	
	private void tickClutchMode() {
        if (this.isEditMode) return;
	    EntityPlayerSP player = this.mc.thePlayer;
		if (player == null) return;
		
		player.setHealth(20.0F); // No fall damage locally

		// Handle delayed retaliation
		if (this.clutchRetaliateTime != 0 && System.currentTimeMillis() >= this.clutchRetaliateTime) {
		    applyClutchKnockback();
		    this.clutchRetaliateTime = 0;
		    this.clutchFalling = true;
		}

		// Fell off platform -> reset (3 blocks below Y=150)
		if (player.posY < 147.0D) {
		    resetClutchMode(false);
			return;
		}
		
		if (!this.clutchFalling) return; // Waiting for player to attack
		
		// Check success: player landed safely near platform level (Y>=150) after at least 500ms
		if (this.clutchHasHit && player.onGround && player.posY >= 149.5D) {
		    if (System.currentTimeMillis() - this.clutchHitMs > 500L) {
		        // Successful clutch!
		        this.mc.theWorld.playSoundEffect(player.posX, player.posY, player.posZ, "random.levelup", 1.0F, 1.0F);
		        // Only reset the hit flag so NPC can hit again immediately
		        this.clutchHasHit = false;
		        this.clutchRetaliateTime = 0;
		    }
		}
	}
	
	private void resetClutchMode(boolean win) {
	    EntityPlayerSP player = this.mc.thePlayer;
	    clearBridgeBlocks(); // clear their placed wool
	    
	    if (!win) {
	        this.mc.theWorld.playSoundEffect(player.posX, player.posY, player.posZ, "mob.villager.death", 1.0F, 1.0F);
	    }
	    
	    this.clutchFalling = false;
	    this.clutchHasHit = false;
	    this.clutchHitMs = 0L;
	    this.mc.theWorld.removeEntityFromWorld(-999);
	    restoreClutchArena();
	    giveClutchStartItems();
	    spawnClutchBot();
	    // Respawn player facing NPC on the platform (shifted 5 blocks in)
	    player.setPositionAndRotation(this.pvpArenaX + 0.5D, 151.0D, this.pvpArenaZ - 2.5D, 180.0F, 0.0F);
		player.motionX = 0; player.motionY = 0; player.motionZ = 0; player.fallDistance = 0;
		
		this.clutchRetaliateTime = 0; // Clear any pending retaliation
	}
	
	private void applyClutchKnockback() {
	    EntityPlayerSP player = this.mc.thePlayer;
	    if (player == null) return;
	    
	    net.minecraft.entity.Entity bot = this.mc.theWorld.getEntityByID(-999);
	    if (bot != null) {
	        this.mc.theWorld.playSoundEffect(bot.posX, bot.posY, bot.posZ, "mob.zombie.say", 1.0F, 1.2F);
	        if (bot instanceof EntityLivingBase) ((EntityLivingBase)bot).swingItem();
	    }
	    
	    // Strong horizontal knockback relative to updated bot position (-4.5 offset)
	    double power = 1.6D + (this.mc.theWorld.rand.nextDouble() * 0.4D);
	    double dx = player.posX - (this.pvpArenaX + 0.5D);
	    double dz = player.posZ - (this.pvpArenaZ - 4.5D);
	    double len = Math.sqrt(dx * dx + dz * dz);
	    
	    if (len < 0.01D) {
	        double angle = this.mc.theWorld.rand.nextDouble() * Math.PI * 2;
	        dx = Math.cos(angle);
	        dz = Math.sin(angle);
	        len = 1.0D;
	    }
	    
	    player.motionY = 0.35D;
	    player.motionX = (dx / len) * power;
	    player.motionZ = (dz / len) * power;
	    player.fallDistance = 0.0F;
	}

    public void toggleEditMode(PracticeModeType mode) {
        if (!this.active || this.activeMode != mode) {
            enter(mode, 150);
        }
        
        this.isEditMode = !this.isEditMode;
        
        if (this.mc.playerController != null) {
            this.mc.playerController.setGameType(this.isEditMode ? 
                net.minecraft.world.WorldSettings.GameType.CREATIVE : 
                net.minecraft.world.WorldSettings.GameType.SURVIVAL);
        }
        
        announce(this.isEditMode ? "\u00a7aEdit Mode: ON (Creative)" : "\u00a7cEdit Mode: OFF (Survival)");
    }

    public boolean isEditMode() {
        return isEditMode;
    }

    public String saveCurrentTemplate() {
        EntityPlayerSP player = this.mc.thePlayer;
        if (player == null) return "No Player";

        BlockPos center = new BlockPos(player.posX, player.posY - 1, player.posZ);
        PracticeMapTemplate template = new PracticeMapTemplate();
        template.capture(this.mc.theWorld, center, 10);
        
        String fileName = this.activeMode.name().toLowerCase() + "_island.json";
        // Absolute path for Dev Environment
        File resourcesDir = new File("d:/SCEClient/src/main/resources/assets/sceclient/practice/templates");
        if (!resourcesDir.exists()) resourcesDir.mkdirs();
        File saveFile = new File(resourcesDir, fileName);
        template.saveToDisk(saveFile);
        
        return saveFile.getAbsolutePath();
    }

    private PracticeMapTemplate getTemplate(String name) {
        // 1. Try Dev Disk (Instant Updates) - Absolute path for dev machine
        File devFile = new File("d:/SCEClient/src/main/resources/assets/sceclient/practice/templates/" + name + ".json");
        if (devFile.exists()) {
            PracticeMapTemplate template = PracticeMapTemplate.loadFromDisk(devFile);
            if (template != null) return template;
        }
        
        // 2. Fallback to JAR resource (Production Release)
        return PracticeMapTemplate.loadFromResource(new ResourceLocation("sceclient", "practice/templates/" + name + ".json"));
    }
}
