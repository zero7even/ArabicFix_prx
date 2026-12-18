package me.Joutar0U.arabicFixBridge;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import org.slf4j.Logger;

import java.nio.file.Path;

@Plugin(
        id = "arabicfixbridge",
        name = "ArabicFixBridge",
        version = "1.0.0",
        description = "Relays ArabicFix chat between backend servers over the Velocity proxy",
        authors = {"Joutar0U"}
)
public final class ArabicFixBridge {
    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;

    private BridgeConfig config;
    private FloodgateHook floodgateHook;

    @Inject
    public ArabicFixBridge(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) {
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        this.config = new BridgeConfig(dataDirectory, logger);
        this.config.load();
        this.floodgateHook = new FloodgateHook(logger);

        MinecraftChannelIdentifier identifier = MinecraftChannelIdentifier.from(config.getChannel());
        server.getChannelRegistrar().register(identifier);
        server.getEventManager().register(this, new ChatRelayListener(server, config, floodgateHook, identifier));

        logger.info("ArabicFixBridge enabled. Listening on channel '{}' (fix-mode={}).",
                config.getChannel(), config.getFixMode());
    }
}
