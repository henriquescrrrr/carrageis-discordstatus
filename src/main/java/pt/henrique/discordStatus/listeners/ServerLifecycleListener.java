package pt.henrique.discordStatus.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;
import pt.henrique.discordStatus.DiscordStatus;
import pt.henrique.discordStatus.discord.LifecycleState;

/**
 * Listens for server lifecycle events and player join/quit.
 * Uses Paper's ServerLoadEvent to detect when the server is fully ready.
 */
public class ServerLifecycleListener implements Listener {

    private final DiscordStatus plugin;

    public ServerLifecycleListener(DiscordStatus plugin) {
        this.plugin = plugin;
    }

    /**
     * Paper's ServerLoadEvent fires when the server is fully loaded and ready.
     * This is the most reliable way to detect "server ready" on Paper 1.21.x.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() == ServerLoadEvent.LoadType.STARTUP) {
            plugin.getLogger().info("Server fully loaded. Sending ready notification.");
            plugin.onServerReady();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Trigger a presence/embed update shortly after player joins
        plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            if (plugin.getBotManager() != null && plugin.getBotManager().isConnected()) {
                plugin.getBotManager().updatePresence();
            }
        }, 20L); // 1 second delay
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        // Trigger a presence/embed update shortly after player leaves
        plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            if (plugin.getBotManager() != null && plugin.getBotManager().isConnected()) {
                plugin.getBotManager().updatePresence();
            }
        }, 20L);
    }
}

