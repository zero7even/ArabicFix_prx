package me.Joutar0U.arabicFix.network;

import me.Joutar0U.arabicFix.ArabicFix;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Collection;

/**
 * Ships local chat messages to the Velocity proxy over a plugin messaging
 * channel so the companion ArabicFixBridge Velocity plugin can relay them to
 * players connected to the other backend servers.
 *
 * This server never needs to receive anything back: the proxy talks to
 * remote players directly, so we only ever register the OUTGOING side of the
 * channel. The {@link PluginMessageListener} registration is kept anyway
 * (Paper requires a listener object to be registered even for
 * outgoing-only channels on some versions) but it simply ignores any data.
 */
public final class NetworkBridge implements PluginMessageListener {
    private final ArabicFix plugin;
    private boolean registered;

    public NetworkBridge(ArabicFix plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        if (!plugin.isNetworkEnabled() || registered) {
            return;
        }
        String channel = plugin.getNetworkChannel();
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, channel);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, channel, this);
        registered = true;
        plugin.getLogger().info("Network chat bridge enabled on channel '" + channel
                + "' as server '" + plugin.getNetworkServerName() + "'.");
    }

    public void disable() {
        if (!registered) {
            return;
        }
        String channel = plugin.getNetworkChannel();
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, channel);
        Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, channel, this);
        registered = false;
    }

    /**
     * Sends a chat message that was already broadcast locally out to the
     * proxy so it can be relayed to players on the other backend servers.
     */
    public void sendChatMessage(String prefix, String playerName, String rawMessage) {
        if (!plugin.isNetworkEnabled() || !registered) {
            return;
        }

        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        if (online.isEmpty()) {
            // No local connection is available to carry the plugin message.
            return;
        }
        Player carrier = online.iterator().next();

        try {
            ByteArrayOutputStream byteStream = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(byteStream);
            out.writeUTF(plugin.getNetworkServerName());
            out.writeUTF(prefix == null ? "" : prefix);
            out.writeUTF(playerName == null ? "" : playerName);
            out.writeUTF(rawMessage == null ? "" : rawMessage);
            carrier.sendPluginMessage(plugin, plugin.getNetworkChannel(), byteStream.toByteArray());
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to send cross-server chat message: " + ex.getMessage());
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        // Backend servers do not need to process anything coming back from
        // the proxy on this channel; the proxy messages remote players
        // directly. Reserved for future use (e.g. server list sync).
    }
}
