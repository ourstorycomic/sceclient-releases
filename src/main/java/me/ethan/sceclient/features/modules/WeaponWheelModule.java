package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.modules.utils.IModuleRenderer;
import me.ethan.sceclient.utils.KeyBinding;
import me.ethan.sceclient.utils.Setting;
import me.ethan.sceclient.gui.utils.GLUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * WeaponWheelModule
 * =================
 * A radial "weapon wheel" that lets the player quickly swap the item they are
 * holding with a pre‑configured slot in their inventory.  A keybind opens the
 * wheel; while held the cursor can be moved over one of the eight segments and
 * left‑clicking will swap the player’s current hotbar slot with the selected
 * inventory slot (the held item is moved back into the chosen slot).  Right
 * clicking a segment while the wheel is open will record the currently held
 * item into that slot so that the layout can be customised on‑the‑fly.
 *
 * An optional button at the centre will automatically populate the wheel with
 * the “important” items found in the player’s main inventory (not the hotbar):
 * fire charge, swords, bows, snowballs, chests, lava/water buckets, golden
 * apples and any block stacks.  When the wheel is opened the list is rebuilt
 * if the setting is enabled.
 *
 * The implementation is mostly rendering code – the actual swap operation
 * simply exchanges the two inventory slots and updates the player’s current
 * hotbar index so the selected item ends up in hand.
 */
public class WeaponWheelModule extends Module {
    public static WeaponWheelModule INSTANCE;

    /* --- Settings ------------------------------------------------------- */
    public final Setting keybind;
    public final Setting autoPopulate;

    /* --- Runtime state -------------------------------------------------- */
    private final int[] wheelSlots = new int[8]; // Stores inventory slot index (0-35)
    private boolean wheelOpen = false;
    private int selectedIndex = -1;
    private boolean swappedThisClick = false;
    private boolean assignedThisClick = false;
    private float pointerX = 0;
    private float pointerY = 0;

    // Visual constants
    private static final int INNER_RADIUS = 30;
    private static final int OUTER_RADIUS = 90;

    // lock initial camera yaw/pitch while wheel is open
    private float lockYaw;
    private float lockPitch;

    public WeaponWheelModule() {
        super("Weapon Wheel", Module.Category.COSMETICS);
        INSTANCE = this;

        new Setting(this, "Controls");
        this.keybind      = new Setting(this, "Toggle Key", "weaponwheel.key").setDefault(new KeyBinding(Keyboard.KEY_R));
        new Setting(this, "Behaviour");
        this.autoPopulate = new Setting(this, "Auto Populate" ).setDefault(true);

        // start with an empty wheel
        for (int i = 0; i < wheelSlots.length; i++) {
            wheelSlots[i] = -1;
        }
    }

    // Called from MixinGuiIngame via a new injection (added below).
    public void onRenderOverlay(ScaledResolution sr) {
        if (Minecraft.getMinecraft().thePlayer == null || Minecraft.getMinecraft().theWorld == null) return;
        if (!ModuleConfig.INSTANCE.isEnabled(this)) return;

        boolean down = ((KeyBinding) keybind.getObject()).isKeyDown();
        Minecraft mc = Minecraft.getMinecraft();
        if (down) {
            if (!wheelOpen) {
                wheelOpen = true;
                lockYaw = mc.thePlayer.rotationYaw;
                lockPitch = mc.thePlayer.rotationPitch;

                // Reset virtual pointer
                pointerX = 0;
                pointerY = 0;

                if (autoPopulate.getBoolean()) {
                    populateImportant();
                }
            }
            // freeze the player's look direction
            mc.thePlayer.rotationYaw = lockYaw;
            mc.thePlayer.rotationPitch = lockPitch;

            // Accumulate mouse delta from MouseHelper (raw input)
            if (mc.mouseHelper != null) {
                pointerX += mc.mouseHelper.deltaX;
                pointerY += mc.mouseHelper.deltaY; // Positive Y is Up (Standard math)
            }

            // Calculate selection based on angle
            double dist = Math.hypot(pointerX, pointerY);
            if (dist > 10) { // Deadzone in center
                // Calculate angle using standard math (0 is Right, 90 is Up)
                // We map this to our visual wheel: 0 is Right (Index 2), -90 is Top (Index 0)
                // Transformation: visualAngle = -mouseAngle
                double angleMouse = Math.toDegrees(Math.atan2(pointerY, pointerX));
                double angleVisual = -angleMouse;

                // 8 segments = 45 degrees each. Index 0 is at -90 degrees.
                // Formula: index = (angleVisual + 90) / 45
                int idx = (int) Math.round((angleVisual + 90) / 45.0);
                selectedIndex = (idx % 8 + 8) % 8; // Handle negative modulus
            } else {
                selectedIndex = -1;
            }

            int guiCx = sr.getScaledWidth() / 2;
            int guiCy = sr.getScaledHeight() / 2;

            drawWheel(guiCx, guiCy);
        } else {
            if (wheelOpen) {
                // Key released - perform swap if item selected
                if (selectedIndex != -1) {
                    swapWithIndex(selectedIndex);
                }
                // restore camera to avoid jump (optional)
                mc.thePlayer.rotationYaw = lockYaw;
                mc.thePlayer.rotationPitch = lockPitch;
            }
            wheelOpen = false;
            selectedIndex = -1;
            swappedThisClick = false;
            assignedThisClick = false;
        }
    }

    /**
     * Populate the wheel with items matching the "important" list from the
     * player's main inventory (slots 9‑35).  Existing contents are overwritten
     * starting at index 0.
     */
    private void populateImportant() {
        InventoryPlayer inv = Minecraft.getMinecraft().thePlayer.inventory;
        // Clear old slots before repopulating
        for (int i = 0; i < wheelSlots.length; i++) {
            wheelSlots[i] = -1;
        }

        List<Integer> foundSlots = new ArrayList<>();

        for (int i = 9; i < 36; i++) { // Chỉ quét túi đồ chính (9-35), bỏ qua slot giáp để tránh lỗi hiển thị
            ItemStack s = inv.getStackInSlot(i);
            if (s == null) continue;
            Item item = s.getItem();

            boolean important = false;
            if (item instanceof net.minecraft.item.ItemSword) important = true;
            if (item == Items.bow) important = true;
            if (item == Items.snowball) important = true;
            if (item == Item.getItemFromBlock(net.minecraft.init.Blocks.chest)) important = true;
            if (item == Items.lava_bucket) important = true;
            if (item == Items.water_bucket) important = true;
            if (item == Items.golden_apple) important = true;
            if (item == Items.fire_charge) important = true;
            
            // Only allow full blocks (Standard blocks), exclude slabs, stairs, etc.
            if (item instanceof ItemBlock) {
                if (((ItemBlock)item).getBlock().isFullCube()) important = true;
            }

            if (important) {
                 foundSlots.add(i);
            }
        }

         // Populate wheel slots with the inventory indices we found
         for (int i = 0; i < wheelSlots.length; i++) {
             if (i < foundSlots.size()) wheelSlots[i] = foundSlots.get(i);
        }
    }

    /**
     * Draws the circular wheel centred on (cx,cy).  Segments containing items
     * are rendered with their item icon; the currently hovered slot is
     * highlighted.
     */
    private void drawWheel(int cx, int cy) {
        Minecraft mc = Minecraft.getMinecraft();

        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        float rIn = INNER_RADIUS;
        float rOut = OUTER_RADIUS;

        // 1. Draw the dark background for all 8 segments
        for (int i = 0; i < 8; i++) {
            float centerAngle = i * 360f / 8f - 90f;
            drawSegment(cx, cy, rIn, rOut, centerAngle - 22.5f, centerAngle + 22.5f, 0x80000000); // Dark background
        }

        // 2. Draw the highlighted segment on top
        if (selectedIndex != -1) {
            float centerAngle = selectedIndex * 360f / 8f - 90f;
            drawSegment(cx, cy, rIn, rOut, centerAngle - 22.5f, centerAngle + 22.5f, 0x99FFFFFF); // Bright highlight
        }

        // Reset color before drawing textured items
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();

        // Draw Items
        for (int i = 0; i < 8; i++) {
            int slotIndex = wheelSlots[i];
            if (slotIndex != -1) {
                ItemStack itemStack = mc.thePlayer.inventory.getStackInSlot(slotIndex);
                if (itemStack == null) continue; // Item might have been moved/used

                float angle = (float)Math.toRadians(i * 360f / 8f - 90f);
                float rItem = (rIn + rOut) / 2f;
                int ix = cx + (int)(Math.cos(angle) * rItem);
                int iy = cy + (int)(Math.sin(angle) * rItem);

                GlStateManager.pushMatrix();
                GlStateManager.translate(ix - 8, iy - 8, 0);
                net.minecraft.client.renderer.RenderHelper.enableGUIStandardItemLighting();
                mc.getRenderItem().zLevel = 100.0f; // Đưa item lên trên cùng để không bị chìm
                mc.getRenderItem().renderItemAndEffectIntoGUI(itemStack, 0, 0);
                mc.getRenderItem().renderItemOverlays(mc.fontRendererObj, itemStack, 0, 0);
                mc.getRenderItem().zLevel = 0.0f;
                net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
                GlStateManager.popMatrix();
            }
        }

        // Draw Center Text (Item Name)
        if (selectedIndex != -1 && wheelSlots[selectedIndex] != -1) {
            ItemStack itemStack = mc.thePlayer.inventory.getStackInSlot(wheelSlots[selectedIndex]);
            if (itemStack == null) return; // Item might have been moved/used

            String name = itemStack.getDisplayName();
            int w = mc.fontRendererObj.getStringWidth(name);
            mc.fontRendererObj.drawStringWithShadow(name, cx - w / 2f, cy - 4, 0xFFFFFFFF);
        } else if (selectedIndex == -1) {
            // Draw refresh icon or text in center if hovering center
            String centerText = "↻";
            int w = mc.fontRendererObj.getStringWidth(centerText);
            mc.fontRendererObj.drawStringWithShadow(centerText, cx - w / 2f, cy - 4, 0xFFCCCCCC);
        }

        GlStateManager.disableBlend();
    }

    // -----------------------------------------------------------------
    // Rendering helpers (single implementation)
    private void drawSegment(float cx, float cy, float rIn, float rOut, float startDeg, float endDeg, int color) {
        float a = ((color >> 24) & 0xFF) / 255f;
        float red = ((color >> 16) & 0xFF) / 255f;
        float green = ((color >> 8) & 0xFF) / 255f;
        float blue = (color & 0xFF) / 255f;

        GL11.glColor4f(red, green, blue, a);
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);

        // Use a dynamic number of segments for a smoother arc
        int segments = (int) Math.max(1, Math.abs(endDeg - startDeg) / 5.0);

        for (int i = 0; i <= segments; i++) {
            float deg = startDeg + (endDeg - startDeg) * i / segments;
            float rad = (float)Math.toRadians(deg);
            float cos = (float)Math.cos(rad);
            float sin = (float)Math.sin(rad);

            // Outer vertex
            GL11.glVertex2f(cx + cos * rOut, cy + sin * rOut);
            // Inner vertex
            GL11.glVertex2f(cx + cos * rIn, cy + sin * rIn);
        }
        GL11.glEnd();
    }

    /**
     * Swap the item in the player's current hotbar slot with the stack stored
     * at the given wheel index.
     *
     * Multiplayer fix: use a single mode-2 windowClick (the "swap with hotbar
     * number key" packet, C0EPacketClickWindow mode=2).  This is an atomic
     * server-side operation — exactly what the game sends when the player presses
     * 1-9 while hovering a slot — so the server cannot reject or revert it.
     * The previous 3-click pick/place approach worked in singleplayer but was
     * rejected on multiplayer servers causing the inventory to snap back.
     */
    private void swapWithIndex(int idx) {
        int targetInvSlot = wheelSlots[idx];
        if (targetInvSlot == -1) return;

        Minecraft mc = Minecraft.getMinecraft();
        InventoryPlayer inv = mc.thePlayer.inventory;
        int currentHotbarSlot = inv.currentItem; // 0-8

        // If the wheel slot IS already a hotbar slot, just select it directly.
        if (targetInvSlot >= 0 && targetInvSlot < 9) {
            inv.currentItem = targetInvSlot;
            swappedThisClick = true;
            return;
        }

        // For main-inventory slots (9-35): capture items, swap client-side immediately,
        // then send the mode-2 hotbar-key-swap packet directly.  Doing the swap in
        // mainInventory[] first (before the packet) gives instant visual feedback and
        // avoids the double-swap that playerController.windowClick() would cause if it
        // also runs container.slotClick() internally.
        ItemStack fromInv    = inv.mainInventory[targetInvSlot];
        ItemStack fromHotbar = inv.mainInventory[currentHotbarSlot];

        // Client-side swap
        inv.mainInventory[currentHotbarSlot] = fromInv;
        inv.mainInventory[targetInvSlot]     = fromHotbar;
        inv.markDirty();

        // Server packet: mode=2, button=hotbar key (0-8), slotId=container slot of target
        // For ContainerPlayer: container slot == InventoryPlayer slot for main inv (9-35)
        net.minecraft.inventory.Container container = mc.thePlayer.openContainer;
        short txId = container.getNextTransactionID(inv);
        mc.thePlayer.sendQueue.addToSendQueue(
            new C0EPacketClickWindow(container.windowId, targetInvSlot, currentHotbarSlot, 2, fromInv, txId)
        );

        swappedThisClick = true;
    }

    /**
     * Write the currently held item into the specified slot.
     */
    // private void assignSlot(int idx) { ... } // Logic for this is complex and not requested, disabling for now.
}
