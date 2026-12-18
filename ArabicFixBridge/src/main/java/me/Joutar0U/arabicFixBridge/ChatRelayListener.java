package me.Joutar0U.arabicFixBridge;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteStreams;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.ChannelIdentifier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * Receives chat relayed from a backend server's ArabicFix NetworkBridge and
 * forwards it to every player currently connected to a DIFFERENT backend
 * server. Players on the same server as the sender already saw the message
 * from the local broadcast, so they are intentionally skipped here.
 */
public final class ChatRelayListener {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .build();

    private final ProxyServer server;
    private final BridgeConfig config;
    private final FloodgateHook floodgateHook;
    private final ChannelIdentifier channelIdentifier;

    public ChatRelayListener(ProxyServer server, BridgeConfig config, FloodgateHook floodgateHook, ChannelIdentifier channelIdentifier) {
        this.server = server;
        this.config = config;
        this.floodgateHook = floodgateHook;
        this.channelIdentifier = channelIdentifier;
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!event.getIdentifier().equals(channelIdentifier)) {
            return;
        }
        if (!(event.getSource() instanceof ServerConnection sourceConnection)) {
            return;
        }
        event.setResult(PluginMessageEvent.ForwardResult.handled());

        ByteArrayDataInput in = ByteStreams.newDataInput(event.getData());
        String sourceServerName;
        String prefix;
        String playerName;
        String rawMessage;
        try {
            sourceServerName = in.readUTF();
            prefix = in.readUTF();
            playerName = in.readUTF();
            rawMessage = in.readUTF();
        } catch (RuntimeException ex) {
            // Malformed payload (wrong plugin/version on the other end); ignore.
            return;
        }

        String sourceServerId = sourceConnection.getServerInfo().getName();
        String fixedMessage = config.getFixMode() == BridgeConfig.FixMode.NONE
                ? rawMessage
                : ArabicTextFixer.fix(rawMessage);

        for (Player recipient : server.getAllPlayers()) {
            if (recipient.getCurrentServer().isEmpty()) {
                continue;
            }
            String recipientServerId = recipient.getCurrentServer().get().getServerInfo().getName();
            if (recipientServerId.equals(sourceServerId)) {
                // Already saw it via the local broadcast on their own server.
                continue;
            }

            String message = shouldFixFor(recipient) ? fixedMessage : rawMessage;
            String rendered = config.getFormat()
                    .replace("<server>", sourceServerName)
                    .replace("<prefix>", prefix == null ? "" : prefix)
                    .replace("<player>", playerName)
                    .replace("<message>", message);
            Component component = LEGACY.deserialize(rendered);
            recipient.sendMessage(component);
        }
    }

    private boolean shouldFixFor(Player recipient) {
        BridgeConfig.FixMode mode = config.getFixMode();
        if (mode == BridgeConfig.FixMode.NONE) {
            return false;
        }
        if (mode == BridgeConfig.FixMode.ALL) {
            return true;
        }
        return floodgateHook.isFloodgatePlayer(recipient.getUniqueId());
    }
}
