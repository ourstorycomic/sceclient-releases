package me.ethan.sceclient.features.tacticalkill.gui;

import me.ethan.sceclient.cosmetics.CosmeticManager;
import me.ethan.sceclient.features.tacticalkill.TacticalKillManager;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * GUI integration for Tactical Kill Animation settings.
 * 
 * This class provides a toggle button for enabling/disabling the tactical kill animation
 * that can be integrated into the existing Cosmetic GUI or used as a standalone settings page.
 * 
 * Usage in existing Cosmetic GUI:
 * 1. Add a new button that calls TacticalKillSettings.toggleTacticalKill when toggled
 * 2. Use isTacticalKillEnabled() to get current state
 */
public class TacticalKillSettings {
    
    /**
     * Gets the current enabled state of the tactical kill animation.
     * Use this for GUI checkbox state.
     * 
     * @return true if tactical kill animation is enabled
     */
    public static boolean isTacticalKillEnabled() {
        return me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKill.getBoolean();
    }
    
    /**
     * Sets the enabled state of the tactical kill animation.
     * Call this when the user toggles the setting in the GUI.
     * 
     * @param enabled true to enable, false to disable
     */
    public static void setTacticalKillEnabled(boolean enabled) {
        me.ethan.sceclient.features.SettingsManager.INSTANCE.animationKill.setValue(enabled);
    }
    
    /**
     * Toggles the tactical kill animation setting.
     * 
     * @return The new state after toggling
     */
    public static boolean toggleTacticalKill() {
        boolean newState = !isTacticalKillEnabled();
        setTacticalKillEnabled(newState);
        return newState;
    }
    
    /**
     * Creates a GUI button for toggling tactical kill animation.
     * 
     * @param buttonId The button ID
     * @param x X position
     * @param y Y position
     * @param width Button width
     * @param height Button height
     * @return Configured GuiButton
     */
    public static GuiButton createToggleButton(int buttonId, int x, int y, int width, int height) {
        String displayText = "Animation Kill: " + (isTacticalKillEnabled() ? "ON" : "OFF");
        GuiButton button = new GuiButton(buttonId, x, y, width, height, displayText);
        return button;
    }
    
    /**
     * Updates the button text to reflect current state.
     * Call this in your GUI's updateScreen() or when the button is pressed.
     * 
     * @param button The button to update
     */
    public static void updateButtonText(GuiButton button) {
        if (button != null) {
            button.displayString = "Animation Kill: " + (isTacticalKillEnabled() ? "ON" : "OFF");
        }
    }
    
    /**
     * Handles button click events. Call this from your GUI's actionPerformed method.
     * 
     * @param button The clicked button
     * @param expectedId The expected button ID for the tactical kill toggle
     * @return true if the button was handled
     */
    public static boolean handleButtonClick(GuiButton button, int expectedId) {
        if (button.id == expectedId) {
            toggleTacticalKill();
            updateButtonText(button);
            return true;
        }
        return false;
    }
    
    /**
     * Integration method for CosmeticManager GUI.
     * This method can be called from GuiCosmetics to add the tactical kill toggle.
     * 
     * Example usage in GuiCosmetics:
     * 
     * @Override
     * public void initGui() {
     *     super.initGui();
     *     // ... other buttons ...
     *     
     *     // Add tactical kill toggle
     *     int buttonId = ...; // Choose an appropriate ID
     *     this.buttonList.add(TacticalKillSettings.createToggleButton(
     *         buttonId, x, y, width, height
     *     ));
     * }
     * 
     * @Override
     * protected void actionPerformed(GuiButton button) {
     *     if (TacticalKillSettings.handleButtonClick(button, tacticalKillButtonId)) {
     *         return;
     *     }
     *     // ... handle other buttons ...
     * }
     */
    public static void integrateWithCosmeticGUI() {
        // This method serves as documentation for integration
        // The actual integration should be done in the GuiCosmetics class
    }
}
