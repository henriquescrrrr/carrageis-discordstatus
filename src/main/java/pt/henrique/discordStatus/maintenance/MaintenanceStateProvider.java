package pt.henrique.discordStatus.maintenance;

import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;
import pt.henrique.discordStatus.DiscordStatus;

import java.util.function.BiConsumer;
import java.util.logging.Logger;

/**
 * Provides maintenance state with caching and change detection.
 * Uses reflection API first, falls back to state.yml.
 */
public class MaintenanceStateProvider {

    private final DiscordStatus plugin;
    private final Logger logger;
    private MaintenanceDetector detector;
    private volatile boolean lastState = false;
    private volatile String lastReason = "";
    private BukkitTask pollTask;
    private volatile BiConsumer<Boolean, String> changeListener;

    public MaintenanceStateProvider(DiscordStatus plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    /**
     * Initialize the maintenance detector (reflection first, then file fallback).
     */
    public void initialize() {
        // Try reflection first
        ReflectionMaintenanceDetector reflectionDetector = new ReflectionMaintenanceDetector(logger);
        if (reflectionDetector.isAvailable()) {
            this.detector = reflectionDetector;
            logger.info(plugin.getLangManager().getRaw("console.maintenance-reflection"));
        } else {
            // Try state file fallback
            StateFileMaintenanceDetector fileDetector = new StateFileMaintenanceDetector(
                    logger, plugin.getDataFolder().getParentFile());
            if (fileDetector.isAvailable()) {
                this.detector = fileDetector;
                logger.info(plugin.getLangManager().getRaw("console.maintenance-file"));
            } else {
                this.detector = null;
                logger.info(plugin.getLangManager().getRaw("console.maintenance-none"));
            }
        }

        // Read initial state
        if (detector != null) {
            lastState = detector.isMaintenanceEnabled();
            lastReason = detector.getMaintenanceReason();
        }
    }

    /**
     * Start polling for maintenance state changes.
     */
    public void startPolling(int intervalSeconds) {
        if (detector == null) return;

        long intervalTicks = intervalSeconds * 20L;
        pollTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            boolean currentState = detector.isMaintenanceEnabled();
            String currentReason = detector.getMaintenanceReason();

            if (currentState != lastState) {
                lastState = currentState;
                lastReason = currentReason;

                if (changeListener != null) {
                    // Run the callback on the main thread
                    Bukkit.getScheduler().runTask(plugin, () ->
                            changeListener.accept(currentState, currentReason));
                }
            } else if (currentState && !currentReason.equals(lastReason)) {
                // Reason changed while maintenance is still on
                lastReason = currentReason;
            }
        }, intervalTicks, intervalTicks);
    }

    /**
     * Stop polling.
     */
    public void stopPolling() {
        if (pollTask != null) {
            pollTask.cancel();
            pollTask = null;
        }
    }

    /**
     * Set a listener for maintenance state changes.
     * Callback receives (isEnabled, reason).
     */
    public void setChangeListener(BiConsumer<Boolean, String> listener) {
        this.changeListener = listener;
    }

    public boolean isMaintenanceEnabled() {
        if (detector == null) return false;
        return lastState;
    }

    public String getMaintenanceReason() {
        if (detector == null) return "";
        return lastReason;
    }

    public boolean isDetectorAvailable() {
        return detector != null;
    }

    public String getDetectionMethod() {
        return detector != null ? detector.getDetectionMethod() : "None";
    }
}

