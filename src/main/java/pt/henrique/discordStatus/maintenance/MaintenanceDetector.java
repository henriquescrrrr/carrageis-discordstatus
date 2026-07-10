package pt.henrique.discordStatus.maintenance;

/**
 * Interface for maintenance state detection.
 */
public interface MaintenanceDetector {

    /**
     * Check if maintenance mode is currently enabled.
     */
    boolean isMaintenanceEnabled();

    /**
     * Get the maintenance reason, or empty string if none.
     */
    String getMaintenanceReason();

    /**
     * Get the name of the detection method being used.
     */
    String getDetectionMethod();

    /**
     * Check if this detector is available/working.
     */
    boolean isAvailable();
}

