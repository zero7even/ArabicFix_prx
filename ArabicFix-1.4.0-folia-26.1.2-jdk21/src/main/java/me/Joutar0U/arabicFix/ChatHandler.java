package me.Joutar0U.arabicFix;

import io.papermc.paper.event.player.AsyncChatEvent;
import me.Joutar0U.arabicFix.actions.ChatActionManager;
import me.Joutar0U.arabicFix.actions.ChatActionResult;
import me.Joutar0U.arabicFix.autoreply.AutoReplyManager;
import me.Joutar0U.arabicFix.chat.ChatBroadcaster;
import me.Joutar0U.arabicFix.hooks.LuckPermsHook;
import me.Joutar0U.arabicFix.moderation.ModerationManager;
import me.Joutar0U.arabicFix.moderation.ModerationResult;
import me.Joutar0U.arabicFix.network.NetworkBridge;
import me.Joutar0U.arabicFix.text.MessageNormalizer;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class ChatHandler implements Listener {
    private static final Pattern LINK_PATTERN = Pattern.compile(
            "(?i)\\b((https?://)?((?:[a-z0-9-]+\\.)+[a-z]{2,})(:\\d{2,5})?(/\\S*)?)"
    );
    private static final PlainTextComponentSerializer PLAIN_TEXT = PlainTextComponentSerializer.plainText();

    private final ArabicFix plugin;
    private final ChatBroadcaster broadcaster;
    private final AutoReplyManager autoReplyManager;
    private final ChatActionManager chatActionManager;
    private final ModerationManager moderationManager;
    private final LuckPermsHook luckPermsHook;
    private final NetworkBridge networkBridge;
    private final Map<UUID, Long> lastChatAt = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastMessage = new ConcurrentHashMap<>();

    public ChatHandler(
            ArabicFix plugin,
            ChatBroadcaster broadcaster,
            AutoReplyManager autoReplyManager,
            ChatActionManager chatActionManager,
            ModerationManager moderationManager,
            LuckPermsHook luckPermsHook,
            NetworkBridge networkBridge
    ) {
        this.plugin = plugin;
        this.broadcaster = broadcaster;
        this.autoReplyManager = autoReplyManager;
        this.chatActionManager = chatActionManager;
        this.moderationManager = moderationManager;
        this.luckPermsHook = luckPermsHook;
        this.networkBridge = networkBridge;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String originalMessage = PLAIN_TEXT.serialize(event.message());
        List<Player> recipients = copyPlayerViewers(event.viewers());

        if (shouldBlockBeforeModeration(player)) {
            event.setCancelled(true);
            return;
        }

        ModerationResult moderationResult = moderationManager.inspect(player, originalMessage);
        if (moderationResult.violation()) {
            boolean blockMessage = moderationManager.apply(player, moderationResult, recipients);
            if (blockMessage) {
                event.setCancelled(true);
                return;
            }
        }

        ChatActionResult actionResult = chatActionManager.process(player, originalMessage, recipients);
        if (actionResult.matched() && actionResult.cancelChatMessage()) {
            event.setCancelled(true);
            return;
        }

        if (shouldBlockStandardControls(player, originalMessage)) {
            event.setCancelled(true);
            return;
        }

        String prefix = plugin.isUseLuckPermsPrefix() ? luckPermsHook.getPrefix(player.getUniqueId()) : "";
        event.setCancelled(true);
        broadcaster.broadcastPlayerChat(prefix, player.getName(), originalMessage, recipients);
        autoReplyManager.process(player, originalMessage, recipients);

        if (networkBridge != null) {
            networkBridge.sendChatMessage(prefix, player.getName(), originalMessage);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        lastChatAt.remove(uuid);
        lastMessage.remove(uuid);
        autoReplyManager.clearPlayer(uuid);
        chatActionManager.clearPlayer(uuid);
    }

    private boolean shouldBlockBeforeModeration(Player player) {
        if (player.hasPermission("arabicfix.chat.bypass")) {
            return false;
        }

        // Local/manual/automatic mutes are always enforced. The general
        // chat-controls switch only controls global mute/delay/repeat/link.
        MuteEntry mute = plugin.getMuteManager().getMute(player.getUniqueId());
        if (mute != null && !player.hasPermission("arabicfix.chat.mute.bypass")) {
            String muteMessage = mute.isPermanent()
                    ? plugin.getMutedMessage().replace("%reason%", mute.getReason()).replace("%time%", "permanent")
                    : plugin.getTempMutedMessage()
                    .replace("%reason%", mute.getReason())
                    .replace("%time%", MuteCommand.formatRemaining(mute.getExpiresAtMillis() - System.currentTimeMillis()));
            broadcaster.sendPrivateMessage(player, muteMessage);
            return true;
        }

        if (plugin.isControlsEnabled()
                && plugin.isGlobalMuteEnabled()
                && !player.hasPermission("arabicfix.chat.globalmute.bypass")) {
            broadcaster.sendPrivateMessage(player, plugin.getGlobalMuteMessage());
            return true;
        }
        return false;
    }

    private boolean shouldBlockStandardControls(Player player, String message) {
        if (!plugin.isControlsEnabled() || player.hasPermission("arabicfix.chat.bypass")) {
            return false;
        }

        if (plugin.isAntiLinkEnabled() && !player.hasPermission("arabicfix.chat.link.bypass") && containsBlockedLink(message)) {
            broadcaster.sendPrivateMessage(player, plugin.getAntiLinkMessage());
            return true;
        }

        String normalized = MessageNormalizer.normalize(message);
        UUID uuid = player.getUniqueId();

        if (plugin.isAntiRepeatEnabled() && !player.hasPermission("arabicfix.chat.repeat.bypass")) {
            String previous = lastMessage.get(uuid);
            if (previous != null && previous.equals(normalized)) {
                broadcaster.sendPrivateMessage(player, plugin.getAntiRepeatMessage());
                return true;
            }
        }

        if (plugin.isDelayEnabled() && plugin.getDelaySeconds() > 0 && !player.hasPermission("arabicfix.chat.delay.bypass")) {
            long now = System.currentTimeMillis();
            long last = lastChatAt.getOrDefault(uuid, 0L);
            long waitMs = (plugin.getDelaySeconds() * 1000L) - (now - last);
            if (waitMs > 0L) {
                long seconds = Math.max(1L, (long) Math.ceil(waitMs / 1000.0));
                broadcaster.sendPrivateMessage(player, plugin.getDelayMessage().replace("%seconds%", String.valueOf(seconds)));
                return true;
            }
            lastChatAt.put(uuid, now);
        }

        lastMessage.put(uuid, normalized);
        return false;
    }

    private boolean containsBlockedLink(String message) {
        if (message == null || message.isEmpty()) {
            return false;
        }
        java.util.regex.Matcher matcher = LINK_PATTERN.matcher(message);
        while (matcher.find()) {
            String domain = matcher.group(3);
            if (domain == null) {
                return true;
            }
            String lowerDomain = domain.toLowerCase(Locale.ROOT);
            boolean allowed = false;
            for (String allowedDomain : plugin.getAllowedLinks()) {
                if (lowerDomain.equals(allowedDomain) || lowerDomain.endsWith("." + allowedDomain)) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                return true;
            }
        }
        return false;
    }

    private static List<Player> copyPlayerViewers(Iterable<Audience> viewers) {
        List<Player> players = new ArrayList<>();
        for (Audience viewer : viewers) {
            if (viewer instanceof Player player) {
                players.add(player);
            }
        }
        return players;
    }
}
