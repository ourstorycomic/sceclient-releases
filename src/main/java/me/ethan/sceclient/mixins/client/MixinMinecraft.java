package me.ethan.sceclient.mixins.client;

import me.ethan.sceclient.interfaces.client.IMixinMinecraft;

import net.minecraft.client.*;
import net.minecraft.client.resources.*;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.injection.callback.*;
import me.ethan.sceclient.*;
import me.ethan.sceclient.config.ModuleConfig;
import me.ethan.sceclient.features.modules.EntityMarkerModule;
import me.ethan.sceclient.features.modules.NoHitDelayModule;
import me.ethan.sceclient.features.modules.ProjectileTrailModule;
import me.ethan.sceclient.features.modules.TriggerSoundModule;
import me.ethan.sceclient.features.modules.ItemPhysicsModule;
import me.ethan.sceclient.features.modules.VoiceModule;
import me.ethan.sceclient.features.tacticalkill.KillAnimationHandler;
import me.ethan.sceclient.features.modules.HitDirectionModule;
import me.ethan.sceclient.features.modules.BowZoomModule;
import org.lwjgl.input.*;
import net.minecraft.client.gui.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import me.ethan.sceclient.features.*;
import org.lwjgl.opengl.*;
import org.lwjgl.*;
import net.minecraft.util.*;
import java.nio.*;
import java.io.*;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.spongepowered.asm.mixin.*;

@Mixin({ Minecraft.class })
public abstract class MixinMinecraft implements IMixinMinecraft
{
    // previously we stored a cached world here; moved to a normal helper class
    // (MenuWorldHolder) because mixins forbid non-private static members.

    @Shadow
    @Final
    private DefaultResourcePack mcDefaultResourcePack;
    @Shadow
    private boolean fullscreen;
    @Shadow
    public int displayWidth;
    @Shadow
    public int displayHeight;
    @Shadow
    public int leftClickCounter;
    
    /**
     * True NoHitDelay: zeros the 6-tick client-side attack cooldown every tick.
     * This allows every physical mouse click to send an attack packet instead
     * of being silently dropped by the leftClickCounter gate.
     * Completely undetectable — no extra packets, just your real click rate.
     */
    @Inject(method = "runTick", at = @At("HEAD"), remap = false)
    private void onRunTick(final CallbackInfo ci) {
        // remember world for menu model rendering (store in helper)
        if (Minecraft.getMinecraft().theWorld instanceof net.minecraft.client.multiplayer.WorldClient) {
            me.ethan.sceclient.utils.MenuWorldHolder.world = (net.minecraft.client.multiplayer.WorldClient)Minecraft.getMinecraft().theWorld;
        } else {
            me.ethan.sceclient.utils.MenuWorldHolder.world = null;
        }

        if (NoHitDelayModule.INSTANCE != null && ModuleConfig.INSTANCE.isEnabled(NoHitDelayModule.INSTANCE)) {
            this.leftClickCounter = 0;
        }
        if (ProjectileTrailModule.INSTANCE != null) {
            ProjectileTrailModule.INSTANCE.onTick(Minecraft.getMinecraft().theWorld);
        }
        if (TriggerSoundModule.INSTANCE != null) {
            TriggerSoundModule.INSTANCE.onTick();
        }
        if (EntityMarkerModule.INSTANCE != null) {
            EntityMarkerModule.INSTANCE.onTick();
        }
        if (HitDirectionModule.INSTANCE != null) {
            HitDirectionModule.INSTANCE.onTick();
        }
        // voice module tick must run every game tick so keybind detection works
        if (VoiceModule.INSTANCE != null && ModuleConfig.INSTANCE.isEnabled(VoiceModule.INSTANCE)) {
            VoiceModule.INSTANCE.onTick();
        }

        // Tactical kill animation tick handler
        KillAnimationHandler.INSTANCE.onClientTick();

        if (ItemPhysicsModule.INSTANCE != null) {
            ItemPhysicsModule.INSTANCE.onUpdate();
        }
        if (me.ethan.sceclient.features.modules.PracticeModule.INSTANCE != null) {
            me.ethan.sceclient.features.modules.PracticeModule.INSTANCE.onTick();
        }
    }

    @Inject(method = "runTick", at = @At("HEAD"), remap = false)
    private void captureWheel(CallbackInfo ci) {
        int d = Mouse.getDWheel();
        if (d != 0) {
            BowZoomModule.lastDWheel += d;
        }
    }

    @Inject(method = { "startGame" }, at = { @At("HEAD") })
    private void startGame(final CallbackInfo ci) {
        Client.INSTANCE.onPreInit();
    }
    
    @Inject(method = { "startGame" }, at = { @At("RETURN") })
    private void postStartGame(final CallbackInfo ci) {
        Client.INSTANCE.onPostInit();
    }
    
    @Inject(method = { "shutdownMinecraftApplet" }, at = { @At("HEAD") })
    private void shutdownMinecraftApplet(final CallbackInfo ci) {
        Client.INSTANCE.onShutdown();
    }
    
    @Inject(method = { "dispatchKeypresses" }, at = { @At("HEAD") })
    private void dispatchKeypresses(final CallbackInfo ci) {
        final int i = (Keyboard.getEventKey() == 0) ? Keyboard.getEventCharacter() : Keyboard.getEventKey();
        if (i != 0 && !Keyboard.isRepeatEvent() && (!(Minecraft.getMinecraft().currentScreen instanceof GuiControls) || (((GuiControls)Minecraft.getMinecraft().currentScreen).time <= Minecraft.getSystemTime() - 20L && Keyboard.getEventKeyState()))) {
            Client.INSTANCE.onKeyPress(i);
        }
    }
    
    @ModifyArg(method = { "createDisplay" }, at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/Display;setTitle(Ljava/lang/String;)V", remap = false))
    private String getDisplayTitle(final String title) {
        return "SCE Client 1.8.9";
    }
    
    @Inject(method = { "toggleFullscreen" }, at = { @At(value = "INVOKE", remap = false, target = "Lorg/lwjgl/opengl/Display;setVSyncEnabled(Z)V", shift = At.Shift.AFTER) })
    private void toggleFullscreen(final CallbackInfo ci) throws LWJGLException {
        if (SettingsManager.INSTANCE.borderlessWindow.getBoolean()) {
            if (this.fullscreen) {
                System.setProperty("org.lwjgl.opengl.Window.undecorated", "true");
                Display.setDisplayMode(Display.getDesktopDisplayMode());
                Display.setLocation(0, 0);
                Display.setFullscreen(false);
            }
            else {
                System.setProperty("org.lwjgl.opengl.Window.undecorated", "false");
                Display.setDisplayMode(new DisplayMode(this.displayWidth, this.displayHeight));
            }
        }
        else {
            Display.setFullscreen(this.fullscreen);
            System.setProperty("org.lwjgl.opengl.Window.undecorated", "false");
        }
        Display.setResizable(false);
        Display.setResizable(true);
    }

    /**
     * @author ethan the Clown.
     */
    @Overwrite
    private void setWindowIcon() {
        if (Util.getOSType() != Util.EnumOS.OSX) {
            try {
                InputStream logoStream = MixinMinecraft.class.getResourceAsStream("/assets/minecraft/sceclient/icons/logo.png");
                if (logoStream != null) {
                    BufferedImage original = ImageIO.read(logoStream);
                    Display.setIcon(new ByteBuffer[] { scaleToIconBuffer(original, 16), scaleToIconBuffer(original, 32) });
                } else {
                    InputStream is1 = this.mcDefaultResourcePack.getInputStreamAssets(new ResourceLocation("icons/icon_16x16.png"));
                    InputStream is2 = this.mcDefaultResourcePack.getInputStreamAssets(new ResourceLocation("icons/icon_32x32.png"));
                    Display.setIcon(new ByteBuffer[] { this.readImageToBuffer(is1), this.readImageToBuffer(is2) });
                }
            }
            catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private static ByteBuffer scaleToIconBuffer(BufferedImage src, int size) {
        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, size, size, null);
        g.dispose();
        int[] pixels = new int[size * size];
        scaled.getRGB(0, 0, size, size, pixels, 0, size);
        ByteBuffer buffer = ByteBuffer.allocateDirect(size * size * 4);
        for (int pixel : pixels) {
            buffer.put((byte) ((pixel >> 16) & 0xFF));
            buffer.put((byte) ((pixel >> 8) & 0xFF));
            buffer.put((byte) (pixel & 0xFF));
            buffer.put((byte) ((pixel >> 24) & 0xFF));
        }
        buffer.flip();
        return buffer;
    }
    
    @Shadow
    protected abstract ByteBuffer readImageToBuffer(final InputStream p0);
    
    /**
     * @author ethan the Clown
     */
    @Overwrite
    public int getLimitFramerate() {
        return (Minecraft.getMinecraft().theWorld == null && Minecraft.getMinecraft().currentScreen != null) ? 60 : Minecraft.getMinecraft().gameSettings.limitFramerate;
    }
    @Inject(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;)V", at = @At("HEAD"))
    private void onLoadWorld(net.minecraft.client.multiplayer.WorldClient worldClientIn, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        // World loading logic - practice module removed
    }

    @Accessor("myNetworkManager")
    public abstract void setMyNetworkManager(net.minecraft.network.NetworkManager nm);
    
    @Accessor("myNetworkManager")
    public abstract net.minecraft.network.NetworkManager getMyNetworkManager();
}
