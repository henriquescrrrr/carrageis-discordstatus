package pt.henrique.discordStatus.i18n;

import org.bukkit.configuration.file.YamlConfiguration;
import pt.henrique.discordStatus.DiscordStatus;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

/**
 * Manages localization for both in-game/console messages and Discord bot fallback strings.
 */
public class LangManager {

    private final DiscordStatus plugin;
    private YamlConfiguration langConfig;
    private String currentLang;

    public LangManager(DiscordStatus plugin) {
        this.plugin = plugin;
        this.currentLang = "pt_PT";
    }

    /**
     * Load the language file for the given locale.
     */
    public void load(String language) {
        this.currentLang = language;

        // Try to load the requested language, falling back to the default locale (pt_PT)
        InputStream stream = plugin.getResource("lang/" + language + ".yml");
        if (stream == null) {
            plugin.getLogger().log(Level.WARNING, "Language file not found: " + language + ".yml, falling back to pt_PT");
            stream = plugin.getResource("lang/pt_PT.yml");
        }

        if (stream != null) {
            langConfig = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } else {
            plugin.getLogger().log(Level.SEVERE, "Could not load any language file!");
            langConfig = new YamlConfiguration();
        }
    }

    /**
     * Get a localized string with placeholder replacement.
     */
    public String get(String key, String... replacements) {
        String value = langConfig.getString(key, "§c[Missing: " + key + "]");

        if (replacements.length % 2 == 0) {
            for (int i = 0; i < replacements.length; i += 2) {
                value = value.replace(replacements[i], replacements[i + 1]);
            }
        }

        // Translate color codes
        value = value.replace('&', '§');

        return value;
    }

    /**
     * Get a localized string with a map of placeholders.
     */
    public String get(String key, Map<String, String> placeholders) {
        String value = langConfig.getString(key, "§c[Missing: " + key + "]");

        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            value = value.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        value = value.replace('&', '§');
        return value;
    }

    /**
     * Get a raw localized string without color code translation (for Discord messages).
     */
    public String getRaw(String key, String... replacements) {
        String value = langConfig.getString(key, "[Missing: " + key + "]");

        if (replacements.length % 2 == 0) {
            for (int i = 0; i < replacements.length; i += 2) {
                value = value.replace(replacements[i], replacements[i + 1]);
            }
        }

        return value;
    }

    /**
     * Get the prefix string.
     */
    public String getPrefix() {
        return get("prefix");
    }

    /**
     * Get current language code.
     */
    public String getCurrentLang() {
        return currentLang;
    }

    /**
     * Build a placeholder map for common server values.
     */
    public static Map<String, String> serverPlaceholders(String serverIp, String version,
                                                          int online, int max, double tps,
                                                          String reason, String status) {
        Map<String, String> map = new HashMap<>();
        map.put("server_ip", serverIp != null ? serverIp : "Desconhecido");
        map.put("version", version != null ? version : "Desconhecido");
        map.put("online", String.valueOf(online));
        map.put("max", String.valueOf(max));
        map.put("tps", String.format("%.1f", tps));
        map.put("reason", reason != null && !reason.isEmpty() ? reason : "Nenhuma razão fornecida");
        map.put("status", status != null ? status : "Desconhecido");
        return map;
    }
}

