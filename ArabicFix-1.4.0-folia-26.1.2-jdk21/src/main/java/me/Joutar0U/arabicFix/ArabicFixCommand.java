package me.Joutar0U.arabicFix;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public final class ArabicFixCommand implements CommandExecutor {
    private final ArabicFix plugin;

    public ArabicFixCommand(ArabicFix plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("arabicfix.reload")) {
                sender.sendMessage(ChatColor.RED + "You do not have permission.");
                return true;
            }
            plugin.reloadLocalConfig();
            sender.sendMessage(ChatColor.GREEN + "ArabicFix config, auto replies, chat actions, and moderation reloaded.");
            return true;
        }

        sender.sendMessage(ChatColor.GOLD + "ArabicFix " + plugin.getDescription().getVersion());
        sender.sendMessage(ChatColor.YELLOW + "Folia-safe: " + ChatColor.WHITE + "true");
        sender.sendMessage(ChatColor.YELLOW + "LuckPerms prefix: " + ChatColor.WHITE + plugin.isUseLuckPermsPrefix());
        sender.sendMessage(ChatColor.YELLOW + "Reload: " + ChatColor.WHITE + "/" + label + " reload");
        return true;
    }
}
