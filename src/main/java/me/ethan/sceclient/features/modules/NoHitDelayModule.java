package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;

/**
 * No Hit Delay — removes the 10-tick (500 ms) damage immunity after being hit.
 *
 * Vanilla sets hurtResistantTime = 20 ticks whenever an entity takes damage; a
 * second hit is only registered once that counter reaches 0.  By zeroing it on
 * every server-tick the player can be hit (and can hit others via server-side
 * cooldown removal on some servers) at full speed.
 *
 * Implementation: MixinEntityPlayerSP.onLivingUpdate injects HEAD and sets
 * hurtResistantTime = 0 when this module is enabled.
 */
public class NoHitDelayModule extends Module {
    public static NoHitDelayModule INSTANCE;

    public NoHitDelayModule() {
        super("No Hit Delay", Module.Category.COMBAT);
        NoHitDelayModule.INSTANCE = this;
    }

    @Override
    public boolean isVisible() {
        return me.ethan.sceclient.utils.RoleManager.INSTANCE.isLocalAdmin();
    }
}
