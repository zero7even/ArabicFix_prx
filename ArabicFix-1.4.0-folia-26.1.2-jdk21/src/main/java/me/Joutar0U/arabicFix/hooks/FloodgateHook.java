package me.Joutar0U.arabicFix.hooks;

import me.Joutar0U.arabicFix.ArabicFix;

import java.lang.reflect.Method;
import java.util.UUID;

public final class FloodgateHook {
    private final ArabicFix plugin;
    private Object api;
    private Method isFloodgatePlayer;

    public FloodgateHook(ArabicFix plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        this.api = null;
        this.isFloodgatePlayer = null;
        try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object instance = apiClass.getMethod("getInstance").invoke(null);
            Method method = apiClass.getMethod("isFloodgatePlayer", UUID.class);
            this.api = instance;
            this.isFloodgatePlayer = method;
            plugin.getLogger().info("Floodgate hook enabled.");
        } catch (Throwable ignored) {
            plugin.getLogger().info("Floodgate not found; BEDROCK_ONLY fixes will be skipped for unknown clients.");
        }
    }

    public boolean isFloodgatePlayer(UUID uuid) {
        Object localApi = this.api;
        Method localMethod = this.isFloodgatePlayer;
        if (localApi == null || localMethod == null || uuid == null) {
            return false;
        }
        try {
            Object result = localMethod.invoke(localApi, uuid);
            return result instanceof Boolean && (Boolean) result;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
