package pt.henrique.discordStatus.maintenance;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Fallback maintenance detector that reads plugins/MaintenancePlugin/state.yml.
 */
public class StateFileMaintenanceDetector implements MaintenanceDetector {

    private final Logger logger;
    private final File stateFile;
    private boolean available;

    public StateFileMaintenanceDetector(Logger logger, File pluginsDir) {
        this.logger = logger;
        this.stateFile = new File(pluginsDir, "MaintenancePlugin/state.yml");
        this.available = stateFile.exists();

        if (available) {
            logger.info("State file maintenance detector initialized: " + stateFile.getAbsolutePath());
        }
    }

    @Override
    public boolean isMaintenanceEnabled() {
        if (!stateFile.exists()) {
            available = false;
            return false;
        }
        available = true;
        try {
            YamlConfiguration config = YamlConfiguration.loadConfiguration(stateFile);
            return config.getBoolean("maintenance", false);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to read maintenance state file", e);
            return false;
        }
    }

    @Override
    public String getMaintenanceReason() {
        if (!stateFile.exists()) return "";
        try {
            YamlConfiguration config = YamlConfiguration.loadConfiguration(stateFile);
            return config.getString("reason", "");
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to read maintenance reason from state file", e);
            return "";
        }
    }

    @Override
    public String getDetectionMethod() {
        return "state.yml File";
    }

    @Override
    public boolean isAvailable() {
        // Re-check file existence
        available = stateFile.exists();
        return available;
    }
}

