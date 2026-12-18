package me.Joutar0U.arabicFixBridge;

import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Minimal properties-file config so this module needs no extra YAML
 * dependency. Lives at plugins/arabicfixbridge/config.properties on the
 * proxy.
 */
public final class BridgeConfig {
    public enum FixMode {
        ALL, BEDROCK_ONLY, NONE;

        static FixMode fromString(String value) {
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

    private final Path file;
    private final Logger logger;

    private String channel;
    private FixMode fixMode;
    private String format;

    public BridgeConfig(Path dataDirectory, Logger logger) {
        this.file = dataDirectory.resolve("config.properties");
        this.logger = logger;
    }

    public void load() {
        Properties properties = new Properties();
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                writeDefaults();
            }
            try (InputStream in = Files.newInputStream(file)) {
                properties.load(in);
            }
        } catch (IOException ex) {
            logger.warn("Failed to load config.properties, using built-in defaults.", ex);
        }

        this.channel = properties.getProperty("channel", "arabicfix:chat").trim();
        this.fixMode = FixMode.fromString(properties.getProperty("fix-mode", "BEDROCK_ONLY"));
        this.format = properties.getProperty("format", "&8[&b<server>&8]&r <prefix><player> &8\u2192 &f<message>");
    }

    private void writeDefaults() throws IOException {
        String defaults = """
                # ArabicFixBridge configuration (Velocity proxy)
                #
                # channel: plugin messaging channel shared with every backend server's
                #          ArabicFix config.yml (network.channel). Must match exactly.
                channel=arabicfix:chat
                #
                # fix-mode: ALL | BEDROCK_ONLY | NONE
                #   ALL          reshape Arabic text for every relayed recipient
                #   BEDROCK_ONLY reshape only for recipients detected as Floodgate/Bedrock
                #                players (requires Floodgate installed on this proxy)
                #   NONE         never reshape, just relay as-is
                fix-mode=BEDROCK_ONLY
                #
                # format: placeholders <server> <prefix> <player> <message>. '&' color
                #         codes and &#RRGGBB hex codes are both supported.
                format=&8[&b<server>&8]&r <prefix><player> &8\u2192 &f<message>
                """;
        try (OutputStream out = Files.newOutputStream(file)) {
            out.write(defaults.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    public String getChannel() {
        return channel;
    }

    public FixMode getFixMode() {
        return fixMode;
    }

    public String getFormat() {
        return format;
    }
}
