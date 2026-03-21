package me.ethan.sceclient.features.modules;

import me.ethan.sceclient.features.Module;
import me.ethan.sceclient.features.*;
import net.minecraft.util.*;
import me.ethan.sceclient.config.*;
import net.minecraft.client.*;
import java.util.*;

public class AutoGGModule extends Module
{
    public static AutoGGModule INSTANCE;
    private long lastTrigger;
    private final String[] triggers;
    
    public AutoGGModule() {
        super("AutoGG", Category.RENDER);
        this.lastTrigger = 0L;
        this.triggers = this.getHypixelTrigger().split("\n");
        AutoGGModule.INSTANCE = this;
    }
    
    public void onChat(final IChatComponent message) {
        if (ModuleConfig.INSTANCE.isEnabled(this) && Minecraft.getMinecraft().getCurrentServerData() != null && Minecraft.getMinecraft().getCurrentServerData().serverIP != null && System.currentTimeMillis() > this.lastTrigger + 1000L) {
            final String unformatted = message.getUnformattedText();
            for (String trigger : this.triggers) {
                if (unformatted.contains(trigger)) {
                    Minecraft.getMinecraft().thePlayer.sendChatMessage("/achat gg");
                    Minecraft.getMinecraft().ingameGUI.getChatGUI().addToSentMessages("/achat gg");
                    this.lastTrigger = System.currentTimeMillis();
                    break;
                }
            }
        }
    }
    
    private String getHypixelTrigger() {
        return "1st Killer - \n1st Place - \nWinner: \n - Damage Dealt - \nWinning Team -\n1st - \nWinners: \nWinner: \nWinning Team: \n won the game!\nTop Seeker: \n1st Place: \nLast team standing!\nWinner #1 (\nTop Survivors\nWinners - \nSumo Duel - \n";
    }
}
