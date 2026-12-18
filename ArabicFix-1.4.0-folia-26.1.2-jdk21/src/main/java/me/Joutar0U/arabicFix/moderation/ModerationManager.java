package me.Joutar0U.arabicFix.moderation;

import me.Joutar0U.arabicFix.ArabicFix;
import me.Joutar0U.arabicFix.chat.ChatBroadcaster;
import me.Joutar0U.arabicFix.text.MessageNormalizer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class ModerationManager {
    private final ArabicFix plugin;
    private final ChatBroadcaster broadcaster;
    private final File file;

    private volatile boolean enabled;
    private volatile boolean badLanguageEnabled;
    private volatile String bypassPermission;
    private volatile boolean logMatchedPhrase;
    private volatile List<CompiledGroup> groups = List.of();
    private volatile int phraseCount;

    public ModerationManager(ArabicFix plugin, ChatBroadcaster broadcaster) {
        this.plugin = plugin;
        this.broadcaster = broadcaster;
        this.file = new File(plugin.getDataFolder(), "moderation.yml");
        reload();
    }

    public void reload() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        this.enabled = config.getBoolean("enabled", true);
        this.badLanguageEnabled = config.getBoolean("bad-language.enabled", true);
        this.bypassPermission = config.getString("bad-language.bypass-permission", "arabicfix.moderation.bypass");
        this.logMatchedPhrase = config.getBoolean("bad-language.log-matched-phrase", false);

        boolean defaultBlockMessage = config.getBoolean("bad-language.defaults.block-message",
                config.getBoolean("bad-language.block-message", true));
        long defaultMuteDuration = parseDurationMillis(
                config.getString("bad-language.defaults.mute-duration",
                        config.getString("bad-language.mute-duration", "5m")),
                300_000L
        );
        boolean defaultPublicEnabled = config.getBoolean("bad-language.defaults.public-response.enabled",
                config.getBoolean("bad-language.public-response.enabled", true));
        long defaultPublicDelay = Math.max(1L, config.getLong("bad-language.defaults.public-response.delay-ticks",
                config.getLong("bad-language.public-response.delay-ticks", 6L)));

        List<CompiledGroup> loadedGroups = new ArrayList<>();
        ConfigurationSection groupsSection = config.getConfigurationSection("bad-language.groups");
        if (groupsSection != null) {
            for (String groupId : groupsSection.getKeys(false)) {
                ConfigurationSection section = groupsSection.getConfigurationSection(groupId);
                if (section == null || !section.getBoolean("enabled", true)) {
                    continue;
                }

                int priority = section.getInt("priority", 0);
                String language = sanitizeLanguage(section.getString("language", "ar"));
                NormalizationMode mode = NormalizationMode.fromConfig(section.getString("normalization", "DEFAULT"));
                boolean blockMessage = section.getBoolean("block-message", defaultBlockMessage);
                long muteDuration = parseDurationMillis(section.getString("mute-duration", null), defaultMuteDuration);
                String reason = section.getString("reason", defaultReason(language));
                boolean publicEnabled = section.getBoolean("public-response.enabled", defaultPublicEnabled);
                long publicDelay = Math.max(1L, section.getLong("public-response.delay-ticks", defaultPublicDelay));
                List<String> publicResponses = cleanList(section.getStringList("public-response.responses"));
                List<String> privateMessages = cleanList(section.getStringList("private-messages"));

                CompiledGroup compiled = compileGroup(
                        groupId,
                        priority,
                        language,
                        mode,
                        blockMessage,
                        muteDuration,
                        reason,
                        publicEnabled,
                        publicDelay,
                        publicResponses,
                        privateMessages,
                        section.getStringList("phrases"),
                        section.getStringList("excludes")
                );
                if (!compiled.phrases().isEmpty()) {
                    loadedGroups.add(compiled);
                }
            }
        }

        // Backward-compatible fallback for pre-v2 moderation.yml files.
        if (loadedGroups.isEmpty()) {
            List<String> legacyResponses = cleanList(config.getStringList("bad-language.public-response.responses"));
            List<String> legacyPrivateMessages = cleanList(config.getStringList("bad-language.private-messages"));
            CompiledGroup legacy = compileGroup(
                    "legacy",
                    0,
                    "ar",
                    NormalizationMode.DEFAULT,
                    config.getBoolean("bad-language.block-message", defaultBlockMessage),
                    parseDurationMillis(config.getString("bad-language.mute-duration", "5m"), defaultMuteDuration),
                    config.getString("bad-language.reason", defaultReason("ar")),
                    config.getBoolean("bad-language.public-response.enabled", defaultPublicEnabled),
                    Math.max(1L, config.getLong("bad-language.public-response.delay-ticks", defaultPublicDelay)),
                    legacyResponses,
                    legacyPrivateMessages,
                    config.getStringList("bad-language.phrases"),
                    config.getStringList("bad-language.excludes")
            );
            if (!legacy.phrases().isEmpty()) {
                loadedGroups.add(legacy);
            }
        }

        loadedGroups.sort(Comparator.comparingInt(CompiledGroup::priority).reversed());
        this.groups = List.copyOf(loadedGroups);
        this.phraseCount = loadedGroups.stream().mapToInt(group -> group.phrases().size()).sum();
        plugin.getLogger().info("Loaded " + phraseCount + " moderation phrases across "
                + loadedGroups.size() + " language groups. enabled=" + isEnabled() + ".");
    }

    public boolean isEnabled() {
        return enabled && badLanguageEnabled;
    }

    public int phraseCount() {
        return phraseCount;
    }

    public int groupCount() {
        return groups.size();
    }

    public ModerationResult inspect(Player player, String originalMessage) {
        if (!isEnabled() || player == null || originalMessage == null) {
            return ModerationResult.allowed();
        }
        if (player.hasPermission("arabicfix.chat.bypass")
                || (!bypassPermission.isBlank() && player.hasPermission(bypassPermission))) {
            return ModerationResult.allowed();
        }

        NormalizedMessage normalizedMessage = NormalizedMessage.from(originalMessage);
        if (normalizedMessage.defaultText().isEmpty() && normalizedMessage.latinLeetText().isEmpty()) {
            return ModerationResult.allowed();
        }

        for (CompiledGroup group : groups) {
            String normalized = normalizedMessage.forMode(group.mode());
            String joined = normalizedMessage.joinedForMode(group.mode());
            if (normalized.isEmpty()) {
                continue;
            }

            boolean excluded = group.excludes().stream()
                    .anyMatch(exclude -> matches(normalized, joined, exclude));
            if (excluded) {
                continue;
            }

            for (CompiledPhrase phrase : group.phrases()) {
                if (matches(normalized, joined, phrase)) {
                    return ModerationResult.violation(
                            group.id(),
                            group.language(),
                            phrase.source(),
                            group.blockMessage(),
                            group.muteDurationMillis(),
                            group.reason(),
                            group.publicResponseEnabled(),
                            group.publicResponseDelayTicks(),
                            group.publicResponses(),
                            group.privateMessages()
                    );
                }
            }
        }
        return ModerationResult.allowed();
    }

    public boolean apply(Player player, ModerationResult result, List<Player> recipients) {
        if (result == null || !result.violation()) {
            return false;
        }

        plugin.getMuteManager().mute(
                player.getUniqueId(),
                player.getName(),
                "AutoModeration/" + result.groupId(),
                result.reason(),
                result.muteDurationMillis()
        );

        String durationText = formatDuration(result.muteDurationMillis(), result.language());
        for (String message : result.privateMessages()) {
            broadcaster.sendPrivateMessage(player, replacePlaceholders(message, player, durationText, result.reason()));
        }

        if (result.publicResponseEnabled() && !result.publicResponses().isEmpty()) {
            String response = result.publicResponses().get(
                    ThreadLocalRandom.current().nextInt(result.publicResponses().size())
            );
            broadcaster.broadcastSystemMessage(
                    replacePlaceholders(response, player, durationText, result.reason()),
                    recipients,
                    result.publicResponseDelayTicks()
            );
        }

        String matched = logMatchedPhrase ? ", phrase=" + result.matchedRule() : "";
        plugin.getLogger().warning("Auto-muted " + player.getName()
                + " for " + durationText
                + " by moderation group=" + result.groupId()
                + matched + ".");
        return result.blockMessage();
    }

    private static CompiledGroup compileGroup(
            String id,
            int priority,
            String language,
            NormalizationMode mode,
            boolean blockMessage,
            long muteDurationMillis,
            String reason,
            boolean publicResponseEnabled,
            long publicResponseDelayTicks,
            List<String> publicResponses,
            List<String> privateMessages,
            List<String> rawPhrases,
            List<String> rawExcludes
    ) {
        Map<String, CompiledPhrase> phrases = new LinkedHashMap<>();
        for (String rawPhrase : rawPhrases) {
            CompiledPhrase phrase = compilePhrase(rawPhrase, mode);
            if (phrase != null) {
                phrases.putIfAbsent(phrase.normalized(), phrase);
            }
        }

        Map<String, CompiledPhrase> excludes = new LinkedHashMap<>();
        for (String rawExclude : rawExcludes) {
            CompiledPhrase exclude = compilePhrase(rawExclude, mode);
            if (exclude != null) {
                excludes.putIfAbsent(exclude.normalized(), exclude);
            }
        }

        return new CompiledGroup(
                id,
                priority,
                language,
                mode,
                blockMessage,
                Math.max(1_000L, muteDurationMillis),
                reason,
                publicResponseEnabled,
                Math.max(1L, publicResponseDelayTicks),
                List.copyOf(publicResponses),
                List.copyOf(privateMessages),
                List.copyOf(phrases.values()),
                List.copyOf(excludes.values())
        );
    }

    private static CompiledPhrase compilePhrase(String source, NormalizationMode mode) {
        if (source == null || source.isBlank()) {
            return null;
        }
        String normalized = normalizeByMode(source, mode);
        if (normalized.isEmpty()) {
            return null;
        }
        return new CompiledPhrase(
                source,
                normalized,
                MessageNormalizer.joinSingleCharacterRuns(normalized)
        );
    }

    private static boolean matches(String normalized, String joined, CompiledPhrase phrase) {
        if (matchesText(normalized, phrase.normalized())) {
            return true;
        }
        return !joined.equals(normalized) && matchesText(joined, phrase.joined());
    }

    private static boolean matchesText(String haystack, String needle) {
        if (needle.indexOf(' ') >= 0) {
            return MessageNormalizer.containsPhrase(haystack, needle);
        }
        return MessageNormalizer.containsWord(haystack, needle);
    }

    private static String normalizeByMode(String value, NormalizationMode mode) {
        return mode == NormalizationMode.LATIN_LEET
                ? MessageNormalizer.normalizeLatinLeetspeakForModeration(value)
                : MessageNormalizer.normalizeForModeration(value);
    }

    private static String replacePlaceholders(String input, Player player, String duration, String reason) {
        return input
                .replace("<player>", player.getName())
                .replace("<duration>", duration)
                .replace("<reason>", reason);
    }

    private static List<String> cleanList(List<String> values) {
        List<String> out = new ArrayList<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                out.add(value);
            }
        }
        return List.copyOf(out);
    }

    private static long parseDurationMillis(String input, long fallback) {
        if (input == null || input.isBlank()) {
            return fallback;
        }
        String value = input.trim().toLowerCase(Locale.ROOT);
        if (value.length() < 2) {
            return fallback;
        }
        long multiplier = switch (value.charAt(value.length() - 1)) {
            case 's' -> 1000L;
            case 'm' -> 60_000L;
            case 'h' -> 3_600_000L;
            case 'd' -> 86_400_000L;
            case 'w' -> 604_800_000L;
            default -> -1L;
        };
        if (multiplier < 0L) {
            return fallback;
        }
        try {
            long amount = Long.parseLong(value.substring(0, value.length() - 1));
            return amount <= 0L ? fallback : Math.multiplyExact(amount, multiplier);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static String formatDuration(long millis, String language) {
        long seconds = Math.max(1L, millis / 1000L);
        String lang = sanitizeLanguage(language);

        if (seconds % 86_400L == 0L) {
            return durationUnit(seconds / 86_400L, lang, "يوم", "jours", "days");
        }
        if (seconds % 3_600L == 0L) {
            return durationUnit(seconds / 3_600L, lang, "ساعة", "heures", "hours");
        }
        if (seconds % 60L == 0L) {
            return durationUnit(seconds / 60L, lang, "دقائق", "minutes", "minutes");
        }
        return durationUnit(seconds, lang, "ثواني", "secondes", "seconds");
    }

    private static String durationUnit(long amount, String language, String ar, String fr, String en) {
        return amount + " " + switch (language) {
            case "fr" -> fr;
            case "en" -> en;
            default -> ar;
        };
    }

    private static String defaultReason(String language) {
        return switch (sanitizeLanguage(language)) {
            case "fr" -> "langage irrespectueux dans le chat";
            case "en" -> "disrespectful language in chat";
            default -> "كلام غير محترم في الشات";
        };
    }

    private static String sanitizeLanguage(String language) {
        if (language == null) {
            return "ar";
        }
        String value = language.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "fr", "en" -> value;
            default -> "ar";
        };
    }

    private enum NormalizationMode {
        DEFAULT,
        LATIN_LEET;

        static NormalizationMode fromConfig(String value) {
            if (value == null) {
                return DEFAULT;
            }
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
            } catch (IllegalArgumentException ignored) {
                return DEFAULT;
            }
        }
    }

    private record CompiledPhrase(String source, String normalized, String joined) {
    }

    private record CompiledGroup(
            String id,
            int priority,
            String language,
            NormalizationMode mode,
            boolean blockMessage,
            long muteDurationMillis,
            String reason,
            boolean publicResponseEnabled,
            long publicResponseDelayTicks,
            List<String> publicResponses,
            List<String> privateMessages,
            List<CompiledPhrase> phrases,
            List<CompiledPhrase> excludes
    ) {
    }

    private record NormalizedMessage(
            String defaultText,
            String joinedDefaultText,
            String latinLeetText,
            String joinedLatinLeetText
    ) {
        static NormalizedMessage from(String original) {
            String defaultText = MessageNormalizer.normalizeForModeration(original);
            String latinText = MessageNormalizer.normalizeLatinLeetspeakForModeration(original);
            return new NormalizedMessage(
                    defaultText,
                    MessageNormalizer.joinSingleCharacterRuns(defaultText),
                    latinText,
                    MessageNormalizer.joinSingleCharacterRuns(latinText)
            );
        }

        String forMode(NormalizationMode mode) {
            return mode == NormalizationMode.LATIN_LEET ? latinLeetText : defaultText;
        }

        String joinedForMode(NormalizationMode mode) {
            return mode == NormalizationMode.LATIN_LEET ? joinedLatinLeetText : joinedDefaultText;
        }
    }
}
