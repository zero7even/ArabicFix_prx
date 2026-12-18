package me.Joutar0U.arabicFix;

import me.Joutar0U.arabicFix.actions.ChatActionManager;
import me.Joutar0U.arabicFix.autoreply.AutoReplyManager;
import me.Joutar0U.arabicFix.chat.ChatBroadcaster;
import me.Joutar0U.arabicFix.hooks.FloodgateHook;
import me.Joutar0U.arabicFix.hooks.LuckPermsHook;
import me.Joutar0U.arabicFix.moderation.ModerationManager;
import me.Joutar0U.arabicFix.network.NetworkBridge;
import org.bukkit.ChatColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ArabicFix extends JavaPlugin {
    private static final Pattern HEX_PATTERN = Pattern.compile("(?i)&?#([0-9a-f]{6})");

    public enum FixMode {
        ALL,
        BEDROCK_ONLY,
        NONE;

        public static FixMode fromConfig(String value) {
            if (value == null) {
                return BEDROCK_ONLY;
            }
            try {
                return FixMode.valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
            } catch (IllegalArgumentException ignored) {
                return BEDROCK_ONLY;
            }
        }
    }

    private String chatFormat;
    private String systemMessagePrefix;
    private FixMode fixMode;
    private MuteManager muteManager;
    private AutoReplyManager autoReplyManager;
    private ChatActionManager chatActionManager;
    private ModerationManager moderationManager;
    private FloodgateHook floodgateHook;
    private LuckPermsHook luckPermsHook;
    private ChatBroadcaster broadcaster;
    private boolean useLuckPermsPrefix;

    private boolean controlsEnabled;
    private boolean globalMuteEnabled;
    private String globalMuteMessage;
    private boolean delayEnabled;
    private int delaySeconds;
    private String delayMessage;
    private boolean antiRepeatEnabled;
    private String antiRepeatMessage;
    private boolean antiLinkEnabled;
    private List<String> allowedLinks;
    private String antiLinkMessage;
    private String mutedMessage;
    private String tempMutedMessage;

    private NetworkBridge networkBridge;
    private boolean networkEnabled;
    private String networkServerName;
    private String networkChannel;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveFeatureResource("auto-replies.yml");
        saveFeatureResource("chat-actions.yml");
        saveFeatureResource("moderation.yml");
        loadPrimaryConfig();

        this.floodgateHook = new FloodgateHook(this);
        this.luckPermsHook = new LuckPermsHook(this);
        this.muteManager = new MuteManager(this);
        this.muteManager.load();
        this.broadcaster = new ChatBroadcaster(this, floodgateHook);
        this.autoReplyManager = new AutoReplyManager(this, broadcaster);
        this.chatActionManager = new ChatActionManager(this, broadcaster);
        this.moderationManager = new ModerationManager(this, broadcaster);
        this.networkBridge = new NetworkBridge(this);
        this.networkBridge.enable();

        PluginManager pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(new ChatHandler(this, broadcaster, autoReplyManager, chatActionManager, moderationManager, luckPermsHook, networkBridge), this);

        registerCommands();

        getLogger().info("ArabicFix 1.4.0 (JDK 21 build) enabled on Folia. fix-mode=" + fixMode
                + ", controls=" + controlsEnabled
                + ", auto-replies=" + autoReplyManager.isEnabled() + " (" + autoReplyManager.ruleCount() + " rules)"
                + ", chat-actions=" + chatActionManager.isEnabled() + " (" + chatActionManager.ruleCount() + " rules)"
                + ", moderation=" + moderationManager.isEnabled() + " (" + moderationManager.phraseCount() + " phrases / " + moderationManager.groupCount() + " groups).");
    }

    @Override
    public void onDisable() {
        if (muteManager != null) {
            muteManager.close();
        }
        if (networkBridge != null) {
            networkBridge.disable();
        }
        getLogger().info("ArabicFix disabled.");
    }

    private void registerCommands() {
        PluginCommand command = getCommand("arabicfix");
        if (command != null) {
            command.setExecutor(new ArabicFixCommand(this));
        }

        MuteCommand amute = new MuteCommand(this, false);
        PluginCommand amuteCommand = getCommand("amute");
        if (amuteCommand != null) {
            amuteCommand.setExecutor(amute);
            amuteCommand.setTabCompleter(amute);
        }

        MuteCommand atempmute = new MuteCommand(this, true);
        PluginCommand atempmuteCommand = getCommand("atempmute");
        if (atempmuteCommand != null) {
            atempmuteCommand.setExecutor(atempmute);
            atempmuteCommand.setTabCompleter(atempmute);
        }
    }

    private void saveFeatureResource(String resourceName) {
        File target = new File(getDataFolder(), resourceName);
        if (!target.exists()) {
            saveResource(resourceName, false);
            return;
        }

        try (InputStream input = getResource(resourceName)) {
            if (input == null) {
                return;
            }

            YamlConfiguration bundled = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(input, StandardCharsets.UTF_8)
            );
            int bundledVersion = bundled.getInt("config-version", 0);
            if (bundledVersion <= 0) {
                return;
            }

            YamlConfiguration current = YamlConfiguration.loadConfiguration(target);
            int currentVersion = current.getInt("config-version", 0);
            if (currentVersion >= bundledVersion) {
                return;
            }

            if ("auto-replies.yml".equals(resourceName) && currentVersion < 2) {
                upgradeLegacyAutoReplyDefaults(current, bundled);
            }
            if ("moderation.yml".equals(resourceName) && currentVersion < 2) {
                upgradeLegacyModerationDefaults(current);
            }

            for (String path : bundled.getKeys(true)) {
                Object defaultValue = bundled.get(path);
                if (defaultValue instanceof ConfigurationSection) {
                    continue;
                }

                if (defaultValue instanceof List<?> defaultList) {
                    List<?> existingList = current.getList(path);
                    List<Object> merged = existingList == null
                            ? new ArrayList<>()
                            : new ArrayList<>(existingList);
                    for (Object value : defaultList) {
                        if (!merged.contains(value)) {
                            merged.add(value);
                        }
                    }
                    current.set(path, merged);
                } else if (!current.contains(path)) {
                    current.set(path, defaultValue);
                }
            }

            current.set("config-version", bundledVersion);
            current.save(target);
            getLogger().info("Updated " + resourceName + " to config version " + bundledVersion
                    + " while preserving existing values.");
        } catch (IOException ex) {
            getLogger().log(java.util.logging.Level.SEVERE,
                    "Failed to update feature config " + resourceName + ".", ex);
        }
    }

    private void upgradeLegacyModerationDefaults(YamlConfiguration current) {
        List<String> legacyPhrases = current.getStringList("bad-language.phrases");
        if (legacyPhrases.isEmpty()) {
            return;
        }

        String base = "bad-language.groups.legacy-custom";
        current.set(base + ".enabled", true);
        current.set(base + ".priority", 40);
        current.set(base + ".language", "ar");
        current.set(base + ".normalization", "DEFAULT");
        current.set(base + ".block-message", current.getBoolean("bad-language.block-message", true));
        current.set(base + ".mute-duration", current.getString("bad-language.mute-duration", "5m"));
        current.set(base + ".reason", current.getString("bad-language.reason", "كلام غير محترم في الشات"));
        current.set(base + ".public-response.enabled",
                current.getBoolean("bad-language.public-response.enabled", true));
        current.set(base + ".public-response.delay-ticks",
                current.getLong("bad-language.public-response.delay-ticks", 6L));
        current.set(base + ".public-response.responses",
                current.getStringList("bad-language.public-response.responses"));
        current.set(base + ".private-messages",
                current.getStringList("bad-language.private-messages"));
        current.set(base + ".phrases", legacyPhrases);
        current.set(base + ".excludes", current.getStringList("bad-language.excludes"));
    }

    private void upgradeLegacyAutoReplyDefaults(
            YamlConfiguration current,
            YamlConfiguration bundled
    ) {
        replaceRuleWhenResponsesMatch(
                current,
                bundled,
                "retirement",
                List.of(
                        "اعتزل خلصنا🤨",
                        "نشوفك بكرة داخل كأن ما صار شيء🙂",
                        "لا تنسى تقفل الباب وراك🚪"
                )
        );
        replaceRuleWhenResponsesMatch(
                current,
                bundled,
                "discord",
                List.of("discord : link 🙂")
        );
    }

    private void replaceRuleWhenResponsesMatch(
            YamlConfiguration current,
            YamlConfiguration bundled,
            String ruleId,
            List<String> legacyResponses
    ) {
        String base = "rules." + ruleId;
        if (!current.getStringList(base + ".responses").equals(legacyResponses)) {
            return;
        }

        ConfigurationSection defaults = bundled.getConfigurationSection(base);
        if (defaults == null) {
            return;
        }

        for (String relativePath : defaults.getKeys(true)) {
            Object value = defaults.get(relativePath);
            if (!(value instanceof ConfigurationSection)) {
                current.set(base + "." + relativePath, value);
            }
        }
    }

    public void reloadLocalConfig() {
        reloadConfig();
        loadPrimaryConfig();
        if (floodgateHook != null) {
            floodgateHook.reload();
        }
        if (luckPermsHook != null) {
            luckPermsHook.reload();
        }
        if (autoReplyManager != null) {
            autoReplyManager.reload();
        }
        if (chatActionManager != null) {
            chatActionManager.reload();
        }
        if (moderationManager != null) {
            moderationManager.reload();
        }
    }

    private void loadPrimaryConfig() {
        this.chatFormat = translateColorCodes(getConfig().getString("chat-format", "<prefix><player> &8→ &f<message>"));
        this.systemMessagePrefix = getConfig().getString("system-message-prefix", "&6&lZero7evenSMP &8: &f");
        this.fixMode = FixMode.fromConfig(getConfig().getString("fix-mode", "BEDROCK_ONLY"));
        this.useLuckPermsPrefix = getConfig().getBoolean("use-luckperms-prefix", true);

        this.controlsEnabled = getConfig().getBoolean("chat-controls.enabled", true);
        this.globalMuteEnabled = getConfig().getBoolean("chat-controls.global-mute.enabled", false);
        this.globalMuteMessage = translateColorCodes(getConfig().getString("chat-controls.global-mute.message", "&cChat is currently muted."));

        this.delayEnabled = getConfig().getBoolean("chat-controls.delay.enabled", true);
        this.delaySeconds = Math.max(0, getConfig().getInt("chat-controls.delay.seconds", 3));
        this.delayMessage = translateColorCodes(getConfig().getString("chat-controls.delay.message", "&cPlease wait %seconds%s before chatting again."));

        this.antiRepeatEnabled = getConfig().getBoolean("chat-controls.anti-repeat.enabled", true);
        this.antiRepeatMessage = translateColorCodes(getConfig().getString("chat-controls.anti-repeat.message", "&cYou cannot repeat the same message!"));

        this.antiLinkEnabled = getConfig().getBoolean("chat-controls.anti-link.enabled", true);
        this.allowedLinks = new ArrayList<>();
        for (String allowed : getConfig().getStringList("chat-controls.anti-link.allowed")) {
            if (allowed != null && !allowed.trim().isEmpty()) {
                this.allowedLinks.add(allowed.trim().toLowerCase(Locale.ROOT));
            }
        }
        this.antiLinkMessage = translateColorCodes(getConfig().getString("chat-controls.anti-link.message", "&cLinks are not allowed in chat!"));
        this.mutedMessage = translateColorCodes(getConfig().getString("chat-controls.local-mute.muted-message", "&cYou are muted. Reason: &f%reason%"));
        this.tempMutedMessage = translateColorCodes(getConfig().getString("chat-controls.local-mute.temp-muted-message", "&cYou are muted for &f%time%&c. Reason: &f%reason%"));

        this.networkEnabled = getConfig().getBoolean("network.enabled", false);
        this.networkServerName = getConfig().getString("network.server-name", "server");
        this.networkChannel = getConfig().getString("network.channel", "arabicfix:chat");
    }

    public String getChatFormat() {
        return chatFormat;
    }

    public String getSystemMessagePrefix() {
        return systemMessagePrefix;
    }

    public FixMode getFixMode() {
        return fixMode;
    }

    public boolean isUseLuckPermsPrefix() {
        return useLuckPermsPrefix;
    }

    public boolean isControlsEnabled() {
        return controlsEnabled;
    }

    public boolean isGlobalMuteEnabled() {
        return globalMuteEnabled;
    }

    public String getGlobalMuteMessage() {
        return globalMuteMessage;
    }

    public boolean isDelayEnabled() {
        return delayEnabled;
    }

    public int getDelaySeconds() {
        return delaySeconds;
    }

    public String getDelayMessage() {
        return delayMessage;
    }

    public boolean isAntiRepeatEnabled() {
        return antiRepeatEnabled;
    }

    public String getAntiRepeatMessage() {
        return antiRepeatMessage;
    }

    public boolean isAntiLinkEnabled() {
        return antiLinkEnabled;
    }

    public List<String> getAllowedLinks() {
        return allowedLinks;
    }

    public String getAntiLinkMessage() {
        return antiLinkMessage;
    }

    public MuteManager getMuteManager() {
        return muteManager;
    }

    public ChatBroadcaster getBroadcaster() {
        return broadcaster;
    }

    public String getMutedMessage() {
        return mutedMessage;
    }

    public String getTempMutedMessage() {
        return tempMutedMessage;
    }

    public NetworkBridge getNetworkBridge() {
        return networkBridge;
    }

    public boolean isNetworkEnabled() {
        return networkEnabled;
    }

    public String getNetworkServerName() {
        return networkServerName;
    }

    public String getNetworkChannel() {
        return networkChannel;
    }

    public static String translateColorCodes(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String withHex = translateHexColors(input);
        return ChatColor.translateAlternateColorCodes('&', withHex);
    }

    public static String translateHexColors(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }

        Matcher matcher = HEX_PATTERN.matcher(input);
        StringBuffer out = new StringBuffer(input.length() + 32);
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("§x");
            for (char c : hex.toCharArray()) {
                replacement.append('§').append(c);
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
