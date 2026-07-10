package pt.henrique.discordStatus.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import pt.henrique.discordStatus.DiscordStatus;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

/**
 * Reads all configuration from config.yml. No web panel needed.
 */
public class PluginConfig {

    private final DiscordStatus plugin;

    // Bot
    private String botToken;
    private String guildId;
    private String channelId;

    // Server display
    private String serverIp;

    // Features
    private boolean lifecycleMessages;
    private boolean statusEmbed;
    private boolean showTps;

    // Intervals
    private int presenceInterval;
    private int embedInterval;
    private int maintenancePollInterval;

    // Status message
    private String statusMessageMode;
    private String statusMessageId; // persisted in data.yml

    // Lifecycle cleanup
    private int lifecycleCleanupMinutes;

    // Presence
    private String presenceTemplate;

    // Embed design
    private String embedTitle;
    private String embedColor;
    private String embedFooter;
    private String embedThumbnailUrl;

    // Templates
    private final Map<String, TemplateConfig> templates = new HashMap<>();

    // Language
    private String language;

    // Data file for persisting status message ID
    private File dataFile;

    public PluginConfig(DiscordStatus plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        // Bot
        botToken = cfg.getString("bot.token", "YOUR_BOT_TOKEN_HERE");
        guildId = cfg.getString("bot.guildId", "");
        channelId = cfg.getString("bot.channelId", "");

        // Server
        serverIp = cfg.getString("server.ip", "play.example.com");

        // Features
        lifecycleMessages = cfg.getBoolean("features.lifecycleMessages", true);
        statusEmbed = cfg.getBoolean("features.statusEmbed", true);
        showTps = cfg.getBoolean("features.showTps", true);

        // Intervals
        presenceInterval = cfg.getInt("intervals.presence", 30);
        embedInterval = cfg.getInt("intervals.embed", 30);
        maintenancePollInterval = cfg.getInt("intervals.maintenancePoll", 3);

        // Status message
        statusMessageMode = cfg.getString("statusMessage.mode", "EDIT_EXISTING");

        // Lifecycle cleanup
        lifecycleCleanupMinutes = cfg.getInt("lifecycle.cleanupMinutes", 0);

        // Presence
        presenceTemplate = cfg.getString("presence.template", "with {online}/{max} players");

        // Embed design
        embedTitle = cfg.getString("embed.title", "📊 Server Status");
        embedColor = cfg.getString("embed.color", "#00FF00");
        embedFooter = cfg.getString("embed.footer", "Last updated");
        embedThumbnailUrl = cfg.getString("embed.thumbnailUrl", "");

        // Templates
        templates.clear();
        ConfigurationSection tmplSection = cfg.getConfigurationSection("templates");
        if (tmplSection != null) {
            for (String key : tmplSection.getKeys(false)) {
                ConfigurationSection ts = tmplSection.getConfigurationSection(key);
                if (ts != null) {
                    templates.put(key, new TemplateConfig(
                            ts.getString("title", ""),
                            ts.getString("description", ""),
                            ts.getString("color", "#000000")
                    ));
                }
            }
        }

        // Language (pt_PT is the default locale)
        language = cfg.getString("language", "pt_PT");

        // Load persisted data (status message ID)
        loadData();
    }

    /**
     * Load persisted data from data.yml (status message ID).
     */
    private void loadData() {
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        if (dataFile.exists()) {
            YamlConfiguration data = YamlConfiguration.loadConfiguration(dataFile);
            statusMessageId = data.getString("statusMessageId", null);
        }
    }

    /**
     * Persist the status message ID to data.yml.
     */
    public void saveStatusMessageId(String messageId) {
        this.statusMessageId = messageId;
        try {
            if (dataFile == null) {
                dataFile = new File(plugin.getDataFolder(), "data.yml");
            }
            YamlConfiguration data = new YamlConfiguration();
            data.set("statusMessageId", messageId);
            data.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to save status message ID", e);
        }
    }

    // ─── Validation ──────────────────────────────────────────────────────────

    public boolean isConfigured() {
        return botToken != null
                && !botToken.isEmpty()
                && !"YOUR_BOT_TOKEN_HERE".equals(botToken);
    }

    public boolean hasChannel() {
        return channelId != null && !channelId.isEmpty();
    }

    // ─── Getters ─────────────────────────────────────────────────────────────

    public String getBotToken() { return botToken; }
    public String getGuildId() { return guildId; }
    public String getChannelId() { return channelId; }
    public String getServerIp() { return serverIp; }
    public boolean isLifecycleMessages() { return lifecycleMessages; }
    public boolean isStatusEmbed() { return statusEmbed; }
    public boolean isShowTps() { return showTps; }
    public int getPresenceInterval() { return presenceInterval; }
    public int getEmbedInterval() { return embedInterval; }
    public int getMaintenancePollInterval() { return maintenancePollInterval; }
    public String getStatusMessageMode() { return statusMessageMode; }
    public String getStatusMessageId() { return statusMessageId; }
    public int getLifecycleCleanupMinutes() { return lifecycleCleanupMinutes; }
    public String getPresenceTemplate() { return presenceTemplate; }
    public String getEmbedTitle() { return embedTitle; }
    public String getEmbedColor() { return embedColor; }
    public String getEmbedFooter() { return embedFooter; }
    public String getEmbedThumbnailUrl() { return embedThumbnailUrl; }
    public Map<String, TemplateConfig> getTemplates() { return templates; }
    public String getLanguage() { return language; }

    // ─── Template config record ──────────────────────────────────────────────

    public record TemplateConfig(String title, String description, String color) {}
}

