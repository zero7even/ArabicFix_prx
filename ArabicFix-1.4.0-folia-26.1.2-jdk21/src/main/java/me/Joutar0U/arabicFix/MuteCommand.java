package me.Joutar0U.arabicFix;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class MuteCommand implements CommandExecutor, TabCompleter {
    private final ArabicFix plugin;
    private final boolean temporary;

    public MuteCommand(ArabicFix plugin, boolean temporary) {
        this.plugin = plugin;
        this.temporary = temporary;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(temporary ? "arabicfix.command.atempmute" : "arabicfix.command.amute")) {
            sender.sendMessage(ArabicFix.translateColorCodes(plugin.getConfig().getString("messages.no-permission", "&cNo permission.")));
            return true;
        }

        if (!temporary && args.length >= 2 && args[0].equalsIgnoreCase("remove")) {
            unmute(sender, args[1]);
            return true;
        }

        if (temporary) {
            if (args.length < 2) {
                sender.sendMessage(ArabicFix.translateColorCodes("&cUsage: /atempmute <player> <duration> [reason]"));
                return true;
            }
            Target target = resolveTarget(args[0]);
            if (target == null) {
                sender.sendMessage(ArabicFix.translateColorCodes("&cCould not resolve player UUID for &f" + args[0] + "&c."));
                return true;
            }
            long duration = parseDurationMillis(args[1]);
            if (duration <= 0L) {
                sender.sendMessage(ArabicFix.translateColorCodes("&cInvalid duration. Examples: 10m, 2h, 3d"));
                return true;
            }
            String reason = join(args, 2, "No reason");
            plugin.getMuteManager().mute(target.uuid(), target.name(), sender.getName(), reason, duration);
            sender.sendMessage(ArabicFix.translateColorCodes("&aTemp-muted &f" + target.name() + " &afor &f" + args[1] + "&a. Reason: &f" + reason));
            notifyTarget(target.uuid(), plugin.getTempMutedMessage().replace("%reason%", reason).replace("%time%", formatRemaining(duration)));
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ArabicFix.translateColorCodes("&cUsage: /amute <player> [reason]"));
            sender.sendMessage(ArabicFix.translateColorCodes("&7Unmute: /amute remove <player>"));
            return true;
        }

        Target target = resolveTarget(args[0]);
        if (target == null) {
            sender.sendMessage(ArabicFix.translateColorCodes("&cCould not resolve player UUID for &f" + args[0] + "&c."));
            return true;
        }
        String reason = join(args, 1, "No reason");
        plugin.getMuteManager().mute(target.uuid(), target.name(), sender.getName(), reason, 0L);
        sender.sendMessage(ArabicFix.translateColorCodes("&aMuted &f" + target.name() + "&a. Reason: &f" + reason));
        notifyTarget(target.uuid(), plugin.getMutedMessage().replace("%reason%", reason).replace("%time%", "permanent"));
        return true;
    }

    private void unmute(CommandSender sender, String targetInput) {
        if (!sender.hasPermission("arabicfix.command.aunmute")) {
            sender.sendMessage(ArabicFix.translateColorCodes(plugin.getConfig().getString("messages.no-permission", "&cNo permission.")));
            return;
        }
        Target target = resolveTarget(targetInput);
        if (target == null) {
            sender.sendMessage(ArabicFix.translateColorCodes("&cCould not resolve player UUID for &f" + targetInput + "&c."));
            return;
        }
        boolean removed = plugin.getMuteManager().unmute(target.uuid());
        sender.sendMessage(ArabicFix.translateColorCodes(removed ? "&aUnmuted &f" + target.name() + "&a." : "&c" + target.name() + " is not muted."));
    }

    private Target resolveTarget(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }

        Player online = Bukkit.getPlayerExact(input);
        if (online != null) {
            return new Target(online.getUniqueId(), online.getName());
        }

        try {
            UUID uuid = UUID.fromString(input);
            OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
            String name = offline.getName() == null ? uuid.toString() : offline.getName();
            return new Target(uuid, name);
        } catch (IllegalArgumentException ignored) {
            // Not a UUID. Continue with name resolution.
        }

        OfflinePlayer offline = Bukkit.getOfflinePlayer(input);
        UUID uuid = offline.getUniqueId();
        if (uuid == null) {
            return null;
        }
        String name = offline.getName() == null ? input : offline.getName();
        return new Target(uuid, name);
    }

    private void notifyTarget(UUID targetUuid, String message) {
        Player target = Bukkit.getPlayer(targetUuid);
        if (target == null) {
            return;
        }
        plugin.getBroadcaster().sendPrivateMessage(target, message);
    }

    private static String join(String[] args, int start, String fallback) {
        if (args.length <= start) {
            return fallback;
        }
        return String.join(" ", Arrays.copyOfRange(args, start, args.length));
    }

    private static long parseDurationMillis(String input) {
        if (input == null || input.length() < 2) {
            return -1L;
        }
        String value = input.trim().toLowerCase(Locale.ROOT);
        long multiplier;
        char unit = value.charAt(value.length() - 1);
        switch (unit) {
            case 's': multiplier = 1000L; break;
            case 'm': multiplier = 60_000L; break;
            case 'h': multiplier = 3_600_000L; break;
            case 'd': multiplier = 86_400_000L; break;
            case 'w': multiplier = 604_800_000L; break;
            default: return -1L;
        }
        try {
            long amount = Long.parseLong(value.substring(0, value.length() - 1));
            if (amount <= 0L) {
                return -1L;
            }
            return Math.multiplyExact(amount, multiplier);
        } catch (Exception ignored) {
            return -1L;
        }
    }

    public static String formatRemaining(long millis) {
        long seconds = Math.max(1L, millis / 1000L);
        long days = seconds / 86400L;
        seconds %= 86400L;
        long hours = seconds / 3600L;
        seconds %= 3600L;
        long minutes = seconds / 60L;
        seconds %= 60L;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            if (!temporary && "remove".startsWith(args[0].toLowerCase(Locale.ROOT))) {
                out.add("remove");
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(player.getName());
                }
            }
            return out;
        }
        if (temporary && args.length == 2) {
            return Arrays.asList("10m", "1h", "12h", "1d", "7d");
        }
        return Collections.emptyList();
    }

    private record Target(UUID uuid, String name) {}
}
