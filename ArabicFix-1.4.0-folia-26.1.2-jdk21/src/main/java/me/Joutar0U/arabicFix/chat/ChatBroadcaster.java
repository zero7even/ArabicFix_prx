package me.Joutar0U.arabicFix.chat;

import me.Joutar0U.arabicFix.ArabicFix;
import me.Joutar0U.arabicFix.ArabicTextFixer;
import me.Joutar0U.arabicFix.hooks.FloodgateHook;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;

public final class ChatBroadcaster {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private final ArabicFix plugin;
    private final FloodgateHook floodgateHook;

    public ChatBroadcaster(ArabicFix plugin, FloodgateHook floodgateHook) {
        this.plugin = plugin;
        this.floodgateHook = floodgateHook;
    }

    public void broadcastPlayerChat(String luckPermsPrefix, String playerName, String originalMessage, Collection<Player> recipients) {
        String fixedMessage = ArabicTextFixer.fix(originalMessage);
        for (Player recipient : recipients) {
            String renderedMessage = shouldFixFor(recipient) ? fixedMessage : originalMessage;
            String formatted = plugin.getChatFormat()
                    .replace("<prefix>", luckPermsPrefix == null ? "" : luckPermsPrefix)
                    .replace("<player>", playerName)
                    .replace("<message>", renderedMessage);
            sendNow(recipient, formatted);
        }

        String consoleFormatted = plugin.getChatFormat()
                .replace("<prefix>", luckPermsPrefix == null ? "" : luckPermsPrefix)
                .replace("<player>", playerName)
                .replace("<message>", originalMessage);
        sendConsole(consoleFormatted, 0L);
    }

    public void broadcastSystemMessage(String response, Collection<Player> recipients, long delayTicks) {
        String rawPrefix = plugin.getSystemMessagePrefix();
        for (Player recipient : recipients) {
            String renderedResponse = shouldFixFor(recipient) ? ArabicTextFixer.fix(response) : response;
            sendDelayed(recipient, rawPrefix + renderedResponse, delayTicks);
        }
        sendConsole(rawPrefix + response, delayTicks);
    }

    public void sendPrivateMessage(Player player, String message) {
        sendPrivateMessage(player, message, 0L);
    }

    public void sendPrivateMessage(Player player, String message, long delayTicks) {
        String rendered = shouldFixFor(player) ? ArabicTextFixer.fix(message) : message;
        if (delayTicks <= 0L) {
            sendNow(player, rendered);
            return;
        }
        sendDelayed(player, rendered, delayTicks);
    }

    private void sendNow(Player player, String legacyText) {
        Component component = deserialize(legacyText);
        player.getScheduler().run(plugin, task -> {
            if (player.isOnline()) {
                player.sendMessage(component);
            }
        }, null);
    }

    private void sendDelayed(Player player, String legacyText, long delayTicks) {
        Component component = deserialize(legacyText);
        player.getScheduler().runDelayed(plugin, task -> {
            if (player.isOnline()) {
                player.sendMessage(component);
            }
        }, null, Math.max(1L, delayTicks));
    }

    private void sendConsole(String legacyText, long delayTicks) {
        Component component = deserialize(legacyText);
        if (delayTicks <= 0L) {
            Bukkit.getGlobalRegionScheduler().run(plugin, task -> Bukkit.getConsoleSender().sendMessage(component));
            return;
        }
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, task -> Bukkit.getConsoleSender().sendMessage(component), Math.max(1L, delayTicks));
    }

    private Component deserialize(String legacyText) {
        return LEGACY.deserialize(ArabicFix.translateColorCodes(legacyText));
    }

    private boolean shouldFixFor(Player recipient) {
        ArabicFix.FixMode mode = plugin.getFixMode();
        if (mode == ArabicFix.FixMode.NONE) {
            return false;
        }
        if (mode == ArabicFix.FixMode.ALL) {
            return true;
        }
        return floodgateHook.isFloodgatePlayer(recipient.getUniqueId());
    }
}
