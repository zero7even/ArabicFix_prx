package me.Joutar0U.arabicFix.hooks;

import me.Joutar0U.arabicFix.ArabicFix;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Optional LuckPerms integration without a hard runtime dependency.
 * Reflection classes and methods are resolved once on load/reload rather than
 * repeatedly looking them up for every chat message.
 */
public final class LuckPermsHook {
    private final ArabicFix plugin;

    private Object luckPerms;
    private Method getUserManager;
    private Method getUser;
    private Method getCachedData;
    private Method getMetaData;
    private Method getPrefix;

    public LuckPermsHook(ArabicFix plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        this.luckPerms = null;
        this.getUserManager = null;
        this.getUser = null;
        this.getCachedData = null;
        this.getMetaData = null;
        this.getPrefix = null;

        try {
            Class<?> providerClass = Class.forName("net.luckperms.api.LuckPermsProvider");
            Class<?> luckPermsClass = Class.forName("net.luckperms.api.LuckPerms");
            Class<?> userManagerClass = Class.forName("net.luckperms.api.model.user.UserManager");
            Class<?> userClass = Class.forName("net.luckperms.api.model.user.User");
            Class<?> cachedDataClass = Class.forName("net.luckperms.api.cacheddata.CachedDataManager");
            Class<?> cachedMetaDataClass = Class.forName("net.luckperms.api.cacheddata.CachedMetaData");

            Object api = providerClass.getMethod("get").invoke(null);
            this.getUserManager = luckPermsClass.getMethod("getUserManager");
            this.getUser = userManagerClass.getMethod("getUser", UUID.class);
            this.getCachedData = userClass.getMethod("getCachedData");
            this.getMetaData = cachedDataClass.getMethod("getMetaData");
            this.getPrefix = cachedMetaDataClass.getMethod("getPrefix");
            this.luckPerms = api;
            plugin.getLogger().info("LuckPerms hook enabled.");
        } catch (Throwable ignored) {
            plugin.getLogger().info("LuckPerms not found; chat prefixes will be empty.");
        }
    }

    public String getPrefix(UUID uuid) {
        Object localApi = this.luckPerms;
        if (localApi == null || uuid == null) {
            return "";
        }

        try {
            Object userManager = getUserManager.invoke(localApi);
            Object user = getUser.invoke(userManager, uuid);
            if (user == null) {
                return "";
            }
            Object cachedData = getCachedData.invoke(user);
            Object metaData = getMetaData.invoke(cachedData);
            Object prefix = getPrefix.invoke(metaData);
            return prefix == null ? "" : ArabicFix.translateColorCodes(prefix.toString());
        } catch (Throwable ignored) {
            return "";
        }
    }
}
