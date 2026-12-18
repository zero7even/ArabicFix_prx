package me.Joutar0U.arabicFix;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

public final class MuteManager {
    private final ArabicFix plugin;
    private final Map<UUID, MuteEntry> mutes = new ConcurrentHashMap<>();
    private final File databaseFile;
    private final ExecutorService databaseExecutor;
    private Connection connection;
    private volatile boolean closing;

    public MuteManager(ArabicFix plugin) {
        this.plugin = plugin;
        this.databaseFile = new File(plugin.getDataFolder(), "mutes.db");
        this.databaseExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ArabicFix-MuteDB");
            thread.setDaemon(true);
            return thread;
        });
    }

    public synchronized void load() {
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("Could not create plugin data folder.");
            }
            openConnection();
            createTables();
            migrateYamlIfPresent();
            loadCache();
            plugin.getLogger().info("Loaded " + mutes.size() + " active UUID mutes from SQLite: " + databaseFile.getName());
        } catch (SQLException e) {
            plugin.getLogger().severe("Could not initialize SQLite mute storage: " + e.getMessage());
        }
    }

    private void openConnection() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            return;
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA busy_timeout=5000");
            statement.execute("PRAGMA synchronous=NORMAL");
        }
    }

    private void createTables() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS mutes (" +
                    "player_uuid TEXT PRIMARY KEY," +
                    "player_name TEXT NOT NULL," +
                    "muted_by TEXT NOT NULL," +
                    "reason TEXT NOT NULL," +
                    "created_at INTEGER NOT NULL," +
                    "expires_at INTEGER NOT NULL" +
                    ")");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_mutes_expires_at ON mutes(expires_at)");
        }
    }

    private void loadCache() throws SQLException {
        mutes.clear();
        long now = System.currentTimeMillis();
        try (PreparedStatement deleteExpired = connection.prepareStatement("DELETE FROM mutes WHERE expires_at > 0 AND expires_at <= ?")) {
            deleteExpired.setLong(1, now);
            deleteExpired.executeUpdate();
        }
        try (PreparedStatement statement = connection.prepareStatement("SELECT player_uuid, player_name, muted_by, reason, created_at, expires_at FROM mutes");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                UUID uuid;
                try {
                    uuid = UUID.fromString(result.getString("player_uuid"));
                } catch (IllegalArgumentException ignored) {
                    continue;
                }
                MuteEntry entry = new MuteEntry(
                        uuid,
                        result.getString("player_name"),
                        result.getString("muted_by"),
                        result.getString("reason"),
                        result.getLong("created_at"),
                        result.getLong("expires_at")
                );
                if (!entry.isExpired()) {
                    mutes.put(uuid, entry);
                }
            }
        }
    }

    private void migrateYamlIfPresent() {
        File yamlFile = new File(plugin.getDataFolder(), "mutes.yml");
        File marker = new File(plugin.getDataFolder(), "mutes-yml-migrated.marker");
        if (!yamlFile.exists() || marker.exists()) {
            return;
        }

        YamlConfiguration data = YamlConfiguration.loadConfiguration(yamlFile);
        ConfigurationSection section = data.getConfigurationSection("mutes");
        if (section == null) {
            createMigrationMarker(marker);
            return;
        }

        int migrated = 0;
        for (String key : section.getKeys(false)) {
            String path = "mutes." + key + ".";
            String playerName = data.getString(path + "player-name", key);
            OfflinePlayer offline = Bukkit.getOfflinePlayer(playerName);
            UUID uuid = offline.getUniqueId();
            if (uuid == null) {
                plugin.getLogger().warning("Skipping YAML mute migration for " + playerName + ": UUID unavailable.");
                continue;
            }
            String mutedBy = data.getString(path + "muted-by", "Console");
            String reason = data.getString(path + "reason", "No reason");
            long createdAt = data.getLong(path + "created-at", System.currentTimeMillis());
            long expiresAt = data.getLong(path + "expires-at", 0L);
            if (expiresAt > 0L && System.currentTimeMillis() >= expiresAt) {
                continue;
            }
            MuteEntry entry = new MuteEntry(uuid, playerName, mutedBy, reason, createdAt, expiresAt);
            try {
                upsertNow(entry);
                migrated++;
            } catch (SQLException e) {
                plugin.getLogger().warning("Could not migrate mute for " + playerName + ": " + e.getMessage());
            }
        }
        createMigrationMarker(marker);
        plugin.getLogger().info("Migrated " + migrated + " old name-based YAML mutes to UUID SQLite storage.");
    }

    private void createMigrationMarker(File marker) {
        try {
            if (!marker.exists() && !marker.createNewFile()) {
                plugin.getLogger().warning("Could not create mute migration marker.");
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Could not create mute migration marker: " + e.getMessage());
        }
    }

    public void mute(UUID playerUuid, String playerName, String mutedBy, String reason, long durationMillis) {
        if (playerUuid == null) {
            throw new IllegalArgumentException("playerUuid cannot be null");
        }
        long now = System.currentTimeMillis();
        long expiresAt = durationMillis <= 0L ? 0L : now + durationMillis;
        MuteEntry entry = new MuteEntry(playerUuid, playerName == null ? playerUuid.toString() : playerName, mutedBy, reason, now, expiresAt);
        mutes.put(playerUuid, entry);
        submitDatabaseTask(() -> {
            try {
                upsertNow(entry);
            } catch (SQLException e) {
                plugin.getLogger().severe("Could not save mute for " + entry.getPlayerName() + ": " + e.getMessage());
            }
        });
    }

    public boolean unmute(UUID playerUuid) {
        if (playerUuid == null) {
            return false;
        }
        boolean removed = mutes.remove(playerUuid) != null;
        submitDelete(playerUuid);
        return removed;
    }

    public MuteEntry getMute(UUID playerUuid) {
        if (playerUuid == null) {
            return null;
        }
        MuteEntry entry = mutes.get(playerUuid);
        if (entry != null && entry.isExpired()) {
            if (mutes.remove(playerUuid, entry)) {
                submitDelete(playerUuid);
            }
            return null;
        }
        return entry;
    }

    public boolean isMuted(UUID playerUuid) {
        return getMute(playerUuid) != null;
    }

    private void submitDelete(UUID playerUuid) {
        submitDatabaseTask(() -> {
            try {
                deleteNow(playerUuid);
            } catch (SQLException e) {
                plugin.getLogger().warning("Could not delete mute for " + playerUuid + ": " + e.getMessage());
            }
        });
    }

    private void submitDatabaseTask(Runnable task) {
        if (closing) {
            return;
        }
        try {
            databaseExecutor.execute(task);
        } catch (RejectedExecutionException ignored) {
            if (!closing) {
                plugin.getLogger().warning("Mute database task was rejected.");
            }
        }
    }

    private synchronized void upsertNow(MuteEntry entry) throws SQLException {
        openConnection();
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO mutes(player_uuid, player_name, muted_by, reason, created_at, expires_at) VALUES(?,?,?,?,?,?) " +
                        "ON CONFLICT(player_uuid) DO UPDATE SET player_name=excluded.player_name, muted_by=excluded.muted_by, reason=excluded.reason, created_at=excluded.created_at, expires_at=excluded.expires_at")) {
            statement.setString(1, entry.getPlayerUuid().toString());
            statement.setString(2, entry.getPlayerName());
            statement.setString(3, entry.getMutedBy());
            statement.setString(4, entry.getReason());
            statement.setLong(5, entry.getCreatedAtMillis());
            statement.setLong(6, entry.getExpiresAtMillis());
            statement.executeUpdate();
        }
    }

    private synchronized void deleteNow(UUID playerUuid) throws SQLException {
        openConnection();
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM mutes WHERE player_uuid = ?")) {
            statement.setString(1, playerUuid.toString());
            statement.executeUpdate();
        }
    }

    public void close() {
        closing = true;
        databaseExecutor.shutdown();
        try {
            if (!databaseExecutor.awaitTermination(10L, TimeUnit.SECONDS)) {
                databaseExecutor.shutdownNow();
                databaseExecutor.awaitTermination(2L, TimeUnit.SECONDS);
            }
        } catch (InterruptedException e) {
            databaseExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }

        synchronized (this) {
            if (connection == null) {
                return;
            }
            try {
                connection.close();
            } catch (SQLException e) {
                plugin.getLogger().warning("Could not close SQLite mute storage: " + e.getMessage());
            } finally {
                connection = null;
            }
        }
    }
}
