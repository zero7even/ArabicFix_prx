package me.Joutar0U.arabicFix.autoreply;

import me.Joutar0U.arabicFix.ArabicFix;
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

public final class AutoReplyManager {
    private final ArabicFix plugin;
    private final ChatBroadcaster broadcaster;
    private final File file;
    private final Object cooldownLock = new Object();
    private final Map<String, Long> globalCooldowns = new HashMap<>();
    private final Map<UUID, Map<String, Long>> playerCooldowns = new HashMap<>();

    private volatile boolean enabled;
    private volatile List<AutoReplyRule> rules = List.of();

    public AutoReplyManager(ArabicFix plugin, ChatBroadcaster broadcaster) {
        this.plugin = plugin;
        this.broadcaster = broadcaster;
        this.file = new File(plugin.getDataFolder(), "auto-replies.yml");
        reload();
    }

    public void reload() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        boolean newEnabled = config.getBoolean("enabled", true);
        int defaultGlobal = Math.max(0, config.getInt("settings.default-global-cooldown-seconds", 30));
        int defaultPlayer = Math.max(0, config.getInt("settings.default-player-cooldown-seconds", 60));
        long defaultDelay = Math.max(1L, config.getLong("settings.default-delay-ticks", 8L));

        List<AutoReplyRule> loaded = new ArrayList<>();
        ConfigurationSection rulesSection = config.getConfigurationSection("rules");
        if (rulesSection != null) {
            for (String id : rulesSection.getKeys(false)) {
                String base = "rules." + id + ".";
                if (!config.getBoolean(base + "enabled", true)) {
                    continue;
                }

                List<String> triggers = normalizeList(config.getStringList(base + "triggers"));
                List<String> excludes = normalizeList(config.getStringList(base + "excludes"));
                List<String> responses = cleanList(config.getStringList(base + "responses"));
                if (triggers.isEmpty() || responses.isEmpty()) {
                    plugin.getLogger().warning("Skipping auto reply '" + id + "': triggers or responses are empty.");
                    continue;
                }

                loaded.add(new AutoReplyRule(
                        id,
                        config.getInt(base + "priority", 0),
                        MatchMode.parse(config.getString(base + "match-mode", "ANY_PHRASE")),
                        triggers,
                        excludes,
                        responses,
                        Math.max(0, Math.min(100, config.getInt(base + "chance-percent", 100))),
                        Math.max(0L, config.getLong(base + "global-cooldown-seconds", defaultGlobal)) * 1000L,
                        Math.max(0L, config.getLong(base + "player-cooldown-seconds", defaultPlayer)) * 1000L,
                        Math.max(1L, config.getLong(base + "delay-ticks", defaultDelay))
                ));
            }
        }

        loaded.sort(Comparator.comparingInt(AutoReplyRule::priority).reversed().thenComparing(AutoReplyRule::id));
        this.enabled = newEnabled;
        this.rules = List.copyOf(loaded);
        synchronized (cooldownLock) {
            globalCooldowns.clear();
            playerCooldowns.clear();
        }
        plugin.getLogger().info("Loaded " + loaded.size() + " auto reply rules. enabled=" + enabled + ".");
    }

    public void process(Player sender, String originalMessage, List<Player> recipients) {
        if (!enabled || sender == null || originalMessage == null || recipients.isEmpty()) {
            return;
        }

        String normalized = MessageNormalizer.normalize(originalMessage);
        if (normalized.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        for (AutoReplyRule rule : rules) {
            if (!rule.matches(normalized)) {
                continue;
            }
            if (rule.chancePercent() < 100 && ThreadLocalRandom.current().nextInt(100) >= rule.chancePercent()) {
                continue;
            }
            if (!claimCooldown(rule, sender.getUniqueId(), now)) {
                continue;
            }

            List<String> responses = rule.responses();
            String response = responses.get(ThreadLocalRandom.current().nextInt(responses.size()))
                    .replace("<player>", sender.getName());
            broadcaster.broadcastSystemMessage(response, recipients, rule.delayTicks());
            return;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int ruleCount() {
        return rules.size();
    }

    public void clearPlayer(UUID uuid) {
        if (uuid == null) {
            return;
        }
        synchronized (cooldownLock) {
            playerCooldowns.remove(uuid);
        }
    }

    private boolean claimCooldown(AutoReplyRule rule, UUID playerUuid, long now) {
        synchronized (cooldownLock) {
            long globalUntil = globalCooldowns.getOrDefault(rule.id(), 0L);
            if (now < globalUntil) {
                return false;
            }

            Map<String, Long> perRule = playerCooldowns.computeIfAbsent(playerUuid, ignored -> new HashMap<>());
            long playerUntil = perRule.getOrDefault(rule.id(), 0L);
            if (now < playerUntil) {
                return false;
            }

            globalCooldowns.put(rule.id(), now + rule.globalCooldownMillis());
            perRule.put(rule.id(), now + rule.playerCooldownMillis());
            return true;
        }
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
            if (value != null && !value.isBlank()) {
                out.add(value);
            }
        }
        return out;
    }
}
