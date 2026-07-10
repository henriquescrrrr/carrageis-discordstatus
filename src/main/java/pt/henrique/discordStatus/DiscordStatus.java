package pt.henrique.discordStatus;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import pt.henrique.discordStatus.commands.DiscordStatusCommand;
import pt.henrique.discordStatus.config.PluginConfig;
import pt.henrique.discordStatus.discord.BotManager;
import pt.henrique.discordStatus.discord.LifecycleState;
import pt.henrique.discordStatus.discord.PresenceUpdater;
import pt.henrique.discordStatus.discord.StatusEmbedManager;
import pt.henrique.discordStatus.i18n.LangManager;
import pt.henrique.discordStatus.listeners.ServerLifecycleListener;
import pt.henrique.discordStatus.maintenance.MaintenanceStateProvider;
import pt.henrique.discordStatus.status.ServerStatusCollector;

import java.util.logging.Level;

public final class DiscordStatus extends JavaPlugin {

    private PluginConfig pluginConfig;
    private LangManager langManager;
    private BotManager botManager;
    private StatusEmbedManager embedManager;
    private PresenceUpdater presenceUpdater;
    private MaintenanceStateProvider maintenanceProvider;
    private ServerStatusCollector statusCollector;
    private boolean serverReady = false;
    private boolean botStarting = false;

    @Override
    public void onEnable() {
        // 1. Load config
        pluginConfig = new PluginConfig(this);

        // 2. Language
        langManager = new LangManager(this);
        langManager.load(pluginConfig.getLanguage());

        // 3. Components
        statusCollector = new ServerStatusCollector();
        maintenanceProvider = new MaintenanceStateProvider(this);
        botManager = new BotManager(this);
        embedManager = new StatusEmbedManager(this);
        presenceUpdater = new PresenceUpdater(this);

        // 4. Listeners
        getServer().getPluginManager().registerEvents(new ServerLifecycleListener(this), this);

        // 5. Commands
        PluginCommand cmd = getCommand("discordstatus");
        if (cmd != null) {
            DiscordStatusCommand handler = new DiscordStatusCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }

        // 6. Check if configured
        if (!pluginConfig.isConfigured()) {
            getLogger().warning("=================================================");
            getLogger().warning("  DiscordStatus is not configured!");
            getLogger().warning("");
            getLogger().warning("  Edit plugins/DiscordStatus/config.yml");
            getLogger().warning("  Set your bot token, guildId and channelId.");
            getLogger().warning("  Then run: /discordstatus reload");
            getLogger().warning("=================================================");
            getLogger().info(langManager.getRaw("console.enabled"));
            return;
        }

        // 7. Start the bot
        startBot();

        getLogger().info(langManager.getRaw("console.enabled"));
    }

    /**
     * Called when Paper fires ServerLoadEvent (server fully ready).
     */
    public void onServerReady() {
        serverReady = true;

        if (botManager != null && botManager.isConnected()) {
            embedManager.sendLifecycleMessage(LifecycleState.READY, null);
            botManager.updatePresence();
            embedManager.updateStatusEmbed();
        }
    }

    @Override
    public void onDisable() {
        if (maintenanceProvider != null) maintenanceProvider.stopPolling();
        if (presenceUpdater != null) presenceUpdater.stop();
        if (botManager != null) botManager.stop();
        if (langManager != null) getLogger().info(langManager.getRaw("console.disabled"));
    }

    /**
     * Reload everything from config.yml.
     */
    public void reload() {
        // Stop existing tasks
        if (maintenanceProvider != null) maintenanceProvider.stopPolling();
        if (presenceUpdater != null) presenceUpdater.stop();
        if (botManager != null && botManager.isConnected()) botManager.shutdown();

        // Reload config
        pluginConfig.load();
        langManager.load(pluginConfig.getLanguage());

        getLogger().info(langManager.getRaw("console.reload-success"));

        // Restart if configured
        if (pluginConfig.isConfigured()) {
            startBot();
        } else {
            getLogger().warning(langManager.getRaw("console.token-missing"));
        }
    }

    private void startBot() {
        if (botStarting) return;
        botStarting = true;

        String token = pluginConfig.getBotToken();
        if (token == null || token.isEmpty() || "YOUR_BOT_TOKEN_HERE".equals(token)) {
            getLogger().warning(langManager.getRaw("console.token-missing"));
            botStarting = false;
            return;
        }

        if (!pluginConfig.hasChannel()) {
            getLogger().warning(langManager.getRaw("console.channel-missing"));
            botStarting = false;
            return;
        }

        // Initialize embed manager with stored message ID
        embedManager.initialize(pluginConfig.getStatusMessageId());

        // Start bot async
        botManager.start(token).thenRun(() -> {
            botStarting = false;
            if (!botManager.isConnected()) return;

            // Send "starting" lifecycle message
            embedManager.sendLifecycleMessage(LifecycleState.STARTING, null);

            // Maintenance detection (must init on main thread)
            getServer().getScheduler().runTask(this, () -> {
                maintenanceProvider.initialize();
                maintenanceProvider.setChangeListener((enabled, reason) -> {
                    if (enabled) {
                        embedManager.sendLifecycleMessage(LifecycleState.MAINTENANCE_ON, reason);
                    } else {
                        embedManager.sendLifecycleMessage(LifecycleState.MAINTENANCE_OFF, null);
                    }
                    botManager.updatePresence();
                    embedManager.updateStatusEmbed();
                });
                maintenanceProvider.startPolling(
                        Math.max(1, pluginConfig.getMaintenancePollInterval()));
            });

            // Start periodic updates
            presenceUpdater.start();

            // If server already ready (late bot connect), send ready message
            if (serverReady) {
                embedManager.sendLifecycleMessage(LifecycleState.READY, null);
                botManager.updatePresence();
                embedManager.updateStatusEmbed();
            }
        }).exceptionally(ex -> {
            botStarting = false;
            getLogger().log(Level.SEVERE, "Failed to start Discord bot: " + ex.getMessage(), ex);
            return null;
        });
    }

    // ─── Getters ─────────────────────────────────────────────────────────────
    public PluginConfig getPluginConfig() { return pluginConfig; }
    public LangManager getLangManager() { return langManager; }
    public BotManager getBotManager() { return botManager; }
    public StatusEmbedManager getEmbedManager() { return embedManager; }
    public PresenceUpdater getPresenceUpdater() { return presenceUpdater; }
    public MaintenanceStateProvider getMaintenanceProvider() { return maintenanceProvider; }
    public ServerStatusCollector getStatusCollector() { return statusCollector; }
}
