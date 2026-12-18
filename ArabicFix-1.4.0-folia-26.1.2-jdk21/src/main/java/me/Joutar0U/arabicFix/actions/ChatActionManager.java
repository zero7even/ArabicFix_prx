package me.Joutar0U.arabicFix.actions;

import me.Joutar0U.arabicFix.ArabicFix;
import me.Joutar0U.arabicFix.autoreply.MatchMode;
import me.Joutar0U.arabicFix.chat.ChatBroadcaster;
import me.Joutar0U.arabicFix.text.MessageNormalizer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ChatActionManager {
    private final ArabicFix plugin;
    private final ChatBroadcaster broadcaster;
    private final File file;
    private final Object cooldownLock = new Object();
    private final Map<UUID, Map<String, Long>> playerCooldowns = new HashMap<>();

    private volatile boolean enabled;
    private volatile List<ChatActionRule> rules = List.of();
    private volatile String bypassPermission = "";
    private volatile String cooldownMessage = "&cانتظر <seconds> ثانية قبل استعمال هذا الاختصار مرة أخرى.";
    private volatile String noPermissionMessage = "&cليس لديك صلاحية استعمال هذا الاختصار.";
    private volatile String commandFailedMessage = "&cتعذر تنفيذ الأمر المرتبط بهذا الاختصار.";

    public ChatActionManager(ArabicFix plugin, ChatBroadcaster broadcaster) {
        this.plugin = plugin;
        this.broadcaster = broadcaster;
        this.file = new File(plugin.getDataFolder(), "chat-actions.yml");
        reload();
    }

    public void reload() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        boolean newEnabled = config.getBoolean("enabled", true);
        int defaultCooldown = Math.max(0,
                config.getInt("settings.default-player-cooldown-seconds", 3));
        long defaultDelay = Math.max(1L,
                config.getLong("settings.default-delay-ticks", 1L));

        this.bypassPermission = clean(config.getString(
                "settings.bypass-permission", ""));
        this.cooldownMessage = config.getString(
                "settings.cooldown-message",
                "&cانتظر <seconds> ثانية قبل استعمال هذا الاختصار مرة أخرى."
        );
        this.noPermissionMessage = config.getString(
                "settings.no-permission-message",
                "&cليس لديك صلاحية استعمال هذا الاختصار."
        );
        this.commandFailedMessage = config.getString(
                "settings.command-failed-message",
                "&cتعذر تنفيذ الأمر المرتبط بهذا الاختصار."
        );

        List<ChatActionRule> loaded = new ArrayList<>();
        ConfigurationSection rulesSection = config.getConfigurationSection("rules");
        if (rulesSection != null) {
            for (String id : rulesSection.getKeys(false)) {
                String base = "rules." + id + ".";
                if (!config.getBoolean(base + "enabled", true)) {
                    continue;
                }

                List<String> triggers = normalizeList(config.getStringList(base + "triggers"));
                List<String> excludes = normalizeList(config.getStringList(base + "excludes"));
                ChatActionType actionType = ChatActionType.parse(
                        config.getString(base + "action", "COMMAND")
                );
                List<String> commands = loadCommands(config, base);
                List<String> responses = cleanList(config.getStringList(base + "responses"));

                if (triggers.isEmpty()) {
                    plugin.getLogger().warning("Skipping chat action '" + id + "': triggers are empty.");
                    continue;
                }
                if (actionType.runsCommand() && commands.isEmpty()) {
                    plugin.getLogger().warning("Skipping chat action '" + id + "': command action has no commands.");
                    continue;
                }
                if (actionType.sendsReply() && responses.isEmpty()) {
                    plugin.getLogger().warning("Skipping chat action '" + id + "': reply action has no responses.");
                    continue;
                }

                loaded.add(new ChatActionRule(
                        id,
                        config.getInt(base + "priority", 0),
                        MatchMode.parse(config.getString(base + "match-mode", "EXACT")),
                        triggers,
                        excludes,
                        actionType,
                        commands,
                        responses,
                        ReplyTarget.parse(config.getString(base + "reply-target", "PLAYER")),
                        config.getBoolean(base + "cancel-chat-message", true),
                        clean(config.getString(base + "permission", "")),
                        Math.max(0L, config.getLong(
                                base + "player-cooldown-seconds", defaultCooldown)) * 1000L,
                        Math.max(1L, config.getLong(base + "delay-ticks", defaultDelay))
                ));
            }
        }

        loaded.sort(Comparator.comparingInt(ChatActionRule::priority)
                .reversed()
                .thenComparing(ChatActionRule::id));
        this.enabled = newEnabled;
        this.rules = List.copyOf(loaded);
        synchronized (cooldownLock) {
            playerCooldowns.clear();
        }
        plugin.getLogger().info("Loaded " + loaded.size() + " chat action rules. enabled=" + enabled + ".");
    }

    public ChatActionResult process(Player player, String originalMessage, List<Player> recipients) {
        if (!enabled || player == null || originalMessage == null) {
            return ChatActionResult.NOT_MATCHED;
        }
        if (!bypassPermission.isEmpty() && player.hasPermission(bypassPermission)) {
            return ChatActionResult.NOT_MATCHED;
        }

        String normalized = MessageNormalizer.normalize(originalMessage);
        if (normalized.isEmpty()) {
            return ChatActionResult.NOT_MATCHED;
        }

        for (ChatActionRule rule : rules) {
            if (!rule.matches(normalized)) {
                continue;
            }

            if (!rule.permission().isEmpty() && !player.hasPermission(rule.permission())) {
                broadcaster.sendPrivateMessage(player, replacePlaceholders(noPermissionMessage, player));
                return new ChatActionResult(true, rule.cancelChatMessage());
            }

            long remaining = claimCooldown(rule, player.getUniqueId(), System.currentTimeMillis());
            if (remaining > 0L) {
                long seconds = Math.max(1L, (long) Math.ceil(remaining / 1000.0));
                broadcaster.sendPrivateMessage(player, replacePlaceholders(cooldownMessage, player)
                        .replace("<seconds>", String.valueOf(seconds)));
                return new ChatActionResult(true, rule.cancelChatMessage());
            }

            execute(rule, player, recipients == null ? List.of() : recipients);
            return new ChatActionResult(true, rule.cancelChatMessage());
        }
        return ChatActionResult.NOT_MATCHED;
    }

    private void execute(ChatActionRule rule, Player player, List<Player> recipients) {
        if (rule.actionType().sendsReply()) {
            List<String> responses = rule.responses();
            String response = replacePlaceholders(
                    responses.get(ThreadLocalRandom.current().nextInt(responses.size())),
                    player
            );
            if (rule.replyTarget() == ReplyTarget.ALL) {
                broadcaster.broadcastSystemMessage(response, recipients, rule.delayTicks());
            } else {
                broadcaster.sendPrivateMessage(player, response, rule.delayTicks());
            }
        }

        if (!rule.actionType().runsCommand()) {
            return;
        }

        player.getScheduler().runDelayed(plugin, task -> {
            if (!player.isOnline()) {
                return;
            }

            boolean allSuccessful = true;
            for (String configuredCommand : rule.commands()) {
                String command = replacePlaceholders(configuredCommand, player);
                while (command.startsWith("/")) {
                    command = command.substring(1);
                }
                command = command.replace('\n', ' ').replace('\r', ' ').trim();
                if (command.isEmpty() || !player.performCommand(command)) {
                    allSuccessful = false;
                }
            }

            if (!allSuccessful && commandFailedMessage != null && !commandFailedMessage.isBlank()) {
                broadcaster.sendPrivateMessage(player,
                        replacePlaceholders(commandFailedMessage, player));
            }
        }, null, rule.delayTicks());
    }

    /**
     * Claims the cooldown when available. Returns zero on success, otherwise
     * the number of milliseconds still remaining.
     */
    private long claimCooldown(ChatActionRule rule, UUID uuid, long now) {
        synchronized (cooldownLock) {
            Map<String, Long> perRule = playerCooldowns.computeIfAbsent(uuid, ignored -> new HashMap<>());
            long until = perRule.getOrDefault(rule.id(), 0L);
            if (now < until) {
                return until - now;
            }
            perRule.put(rule.id(), now + rule.playerCooldownMillis());
            return 0L;
        }
    }

    public void clearPlayer(UUID uuid) {
        if (uuid == null) {
            return;
        }
        synchronized (cooldownLock) {
            playerCooldowns.remove(uuid);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int ruleCount() {
        return rules.size();
    }

    private static List<String> loadCommands(YamlConfiguration config, String base) {
        List<String> commands = cleanList(config.getStringList(base + "commands"));
        if (!commands.isEmpty()) {
            return commands;
        }
        String single = clean(config.getString(base + "command", ""));
        return single.isEmpty() ? List.of() : List.of(single);
    }

    private static List<String> normalizeList(List<String> values) {
        List<String> out = new ArrayList<>();
        for (String value : values) {
            String normalized = MessageNormalizer.normalize(value);
            if (!normalized.isEmpty()) {
                out.add(normalized);
            }
        }
        return out;
    }

    private static List<String> cleanList(List<String> values) {
        List<String> out = new ArrayList<>();
        for (String value : values) {
            String cleaned = clean(value);
            if (!cleaned.isEmpty()) {
                out.add(cleaned);
            }
        }
        return out;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static String replacePlaceholders(String value, Player player) {
        if (value == null) {
            return "";
        }
        return value
                .replace("<player>", player.getName())
                .replace("%player%", player.getName())
                .replace("<uuid>", player.getUniqueId().toString())
                .replace("%uuid%", player.getUniqueId().toString());
    }
}
