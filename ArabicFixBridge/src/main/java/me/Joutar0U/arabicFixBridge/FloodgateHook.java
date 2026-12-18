package me.Joutar0U.arabicFixBridge;

import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Same reflective Floodgate lookup as the Paper plugin's FloodgateHook.
 * Floodgate exposes the same org.geysermc.floodgate.api.FloodgateApi class
 * whether it's installed on a backend server or on the Velocity proxy, so
 * this works unchanged as long as Floodgate (proxy build) is present here.
 * If Floodgate is not installed on the proxy, BEDROCK_ONLY simply falls
 * back to treating every recipient as a Java Edition player.
 */
public final class FloodgateHook {
    private final Logger logger;
    private Object api;
    private Method isFloodgatePlayer;

    public FloodgateHook(Logger logger) {
        this.logger = logger;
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
            logger.info("Floodgate hook enabled.");
        } catch (Throwable ignored) {
            logger.info("Floodgate not found on the proxy; BEDROCK_ONLY fixes will be skipped for unknown clients.");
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
