package pt.henrique.discordStatus.status;

import org.bukkit.Bukkit;
import org.bukkit.Server;

/**
 * Collects server status information (online players, TPS, version).
 */
public class ServerStatusCollector {

    /**
     * Get the number of online players.
     */
    public int getOnlinePlayers() {
        return Bukkit.getOnlinePlayers().size();
    }

    /**
     * Get the maximum player count.
     */
    public int getMaxPlayers() {
        return Bukkit.getMaxPlayers();
    }

    /**
     * Get the current TPS (1-minute average).
     * Paper API provides this directly.
     */
    public double getTps() {
        double[] tps = Bukkit.getTPS();
        return Math.min(tps[0], 20.0); // Cap at 20
    }

    /**
     * Get the server version string.
     */
    public String getVersion() {
        return Bukkit.getMinecraftVersion();
    }

    /**
     * Get the MSPT (milliseconds per tick).
     * Paper API provides this directly.
     */
    public double getMspt() {
        try {
            return Bukkit.getAverageTickTime();
        } catch (Exception e) {
            return -1;
        }
    }
}

