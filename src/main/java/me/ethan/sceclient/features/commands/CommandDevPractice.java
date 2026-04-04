package me.ethan.sceclient.features.commands;

import me.ethan.sceclient.features.practice.PracticeSessionManager;
import me.ethan.sceclient.features.practice.PracticeModeType;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import java.util.Arrays;
import java.util.List;

public class CommandDevPractice extends CommandBase {

    @Override
    public String getCommandName() {
        return "devpractice";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/devpractice edit <mode> | save";
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            sender.addChatMessage(new ChatComponentText(EnumChatFormatting.RED + getCommandUsage(sender)));
            return;
        }

        PracticeSessionManager mgr = PracticeSessionManager.getInstance();

        if (args[0].equalsIgnoreCase("edit")) {
            if (args.length < 2) {
                sender.addChatMessage(new ChatComponentText(EnumChatFormatting.RED + "/devpractice edit <BRIDGE|CLUTCH|PVP|BLOCK_IN>"));
                return;
            }
            try {
                PracticeModeType mode = PracticeModeType.valueOf(args[1].toUpperCase());
                mgr.toggleEditMode(mode);
                sender.addChatMessage(new ChatComponentText(EnumChatFormatting.GREEN + "Edit Mode: " + (mgr.isEditMode() ? "ON" : "OFF")));
            } catch (IllegalArgumentException e) {
                sender.addChatMessage(new ChatComponentText(EnumChatFormatting.RED + "Invalid mode: " + args[1]));
            }
        } else if (args[0].equalsIgnoreCase("save")) {
            if (mgr.isEditMode()) {
                String result = mgr.saveCurrentTemplate();
                sender.addChatMessage(new ChatComponentText(EnumChatFormatting.GREEN + "Template Saved: " + result));
            } else {
                sender.addChatMessage(new ChatComponentText(EnumChatFormatting.RED + "Must be in Edit Mode to save!"));
            }
        }
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0; // Accessible to player in dev
    }

    @Override
    public List<String> getCommandAliases() {
        return Arrays.asList("dp");
    }
}
