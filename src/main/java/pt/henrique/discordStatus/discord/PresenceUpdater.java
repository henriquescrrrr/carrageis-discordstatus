package pt.henrique.discordStatus.discord;

import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;
import pt.henrique.discordStatus.DiscordStatus;
import pt.henrique.discordStatus.config.PluginConfig;

/**
 * Periodically updates the Discord presence and status embed.
 */
public class PresenceUpdater {

    private final DiscordStatus plugin;
    private BukkitTask presenceTask;
    private BukkitTask embedTask;

    public PresenceUpdater(DiscordStatus plugin) {
        this.plugin = plugin;
    }

    /**
     * Start the periodic update tasks.
     */
    public void start() {
        PluginConfig config = plugin.getPluginConfig();

        long presenceTicks = Math.max(5, config.getPresenceInterval()) * 20L;
        presenceTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            try {
                plugin.getBotManager().updatePresence();
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to update presence: " + e.getMessage());
            }
        }, 60L, presenceTicks); // Initial delay of 3 seconds

        long embedTicks = Math.max(5, config.getEmbedInterval()) * 20L;
        embedTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            try {
                plugin.getEmbedManager().updateStatusEmbed();
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to update status embed: " + e.getMessage());
            }
        }, 100L, embedTicks); // Initial delay of 5 seconds
    }

    /**
     * Stop all update tasks.
     */
    public void stop() {
        if (presenceTask != null) {
            presenceTask.cancel();
            presenceTask = null;
        }
        if (embedTask != null) {
            embedTask.cancel();
            embedTask = null;
        }
    }

    /**
     * Restart tasks with potentially new intervals.
     */
    public void restart() {
        stop();
        start();
    }
}
