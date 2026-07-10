package pt.henrique.discordStatus.maintenance;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Detects maintenance mode via reflection on the MaintenancePlugin.
 * Calls:
 *  - public boolean isMaintenanceEnabled()
 *  - public String getMaintenanceReason()
 */
public class ReflectionMaintenanceDetector implements MaintenanceDetector {

    private final Logger logger;
    private Object pluginInstance;
    private Method isMaintenanceEnabledMethod;
    private Method getMaintenanceReasonMethod;
    private boolean available;

    public ReflectionMaintenanceDetector(Logger logger) {
        this.logger = logger;
        this.available = false;
        initialize();
    }

    private void initialize() {
        try {
            Plugin maintenancePlugin = Bukkit.getPluginManager().getPlugin("MaintenancePlugin");
            if (maintenancePlugin == null || !maintenancePlugin.isEnabled()) {
                available = false;
                return;
            }

            pluginInstance = maintenancePlugin;
            Class<?> clazz = maintenancePlugin.getClass();

            isMaintenanceEnabledMethod = clazz.getMethod("isMaintenanceEnabled");
            getMaintenanceReasonMethod = clazz.getMethod("getMaintenanceReason");

            // Verify return types
            if (isMaintenanceEnabledMethod.getReturnType() != boolean.class
                    && isMaintenanceEnabledMethod.getReturnType() != Boolean.class) {
                logger.warning("MaintenancePlugin.isMaintenanceEnabled() does not return boolean");
                available = false;
                return;
            }

            available = true;
            logger.info("Reflection maintenance detector initialized successfully.");
        } catch (NoSuchMethodException e) {
            logger.log(Level.WARNING, "MaintenancePlugin does not have expected methods. " +
                    "Falling back to state.yml.", e);
            available = false;
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to initialize reflection maintenance detector.", e);
            available = false;
        }
    }

    @Override
    public boolean isMaintenanceEnabled() {
        if (!available) return false;
        try {
            return (boolean) isMaintenanceEnabledMethod.invoke(pluginInstance);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to invoke isMaintenanceEnabled()", e);
            return false;
        }
    }

    @Override
    public String getMaintenanceReason() {
        if (!available) return "";
        try {
            Object result = getMaintenanceReasonMethod.invoke(pluginInstance);
            return result != null ? result.toString() : "";
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to invoke getMaintenanceReason()", e);
            return "";
        }
    }

    @Override
    public String getDetectionMethod() {
        return "Reflection API";
    }

    @Override
    public boolean isAvailable() {
        return available;
    }
}

