package pt.henrique.discordStatus.discord;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.interactions.commands.SlashCommandInteraction;
import net.dv8tion.jda.api.requests.ErrorResponse;
import pt.henrique.discordStatus.DiscordStatus;
import pt.henrique.discordStatus.config.PluginConfig;
import pt.henrique.discordStatus.i18n.LangManager;

import java.awt.Color;
import java.time.Instant;
import java.util.Map;
import java.util.logging.Level;

/**
 * Manages the persistent status embed and lifecycle messages.
 * Ensures exactly ONE status message exists (no spam).
 */
public class StatusEmbedManager {

    private final DiscordStatus plugin;
    private volatile String statusMessageId;
    /** Set while the embed edit is failing, so an outage logs one line rather than one per interval. */
    private volatile boolean editFailureReported = false;
    /** Same, for a channel ID that does not resolve. */
    private volatile boolean channelMissingReported = false;

    public StatusEmbedManager(DiscordStatus plugin) {
        this.plugin = plugin;
    }

    /**
     * Initialize with a stored message ID.
     */
    public void initialize(String storedMessageId) {
        this.statusMessageId = storedMessageId;
    }

    /**
     * Send a lifecycle message (separate messages, not the persistent embed).
     */
    public void sendLifecycleMessage(LifecycleState state, String reason) {
        PluginConfig config = plugin.getPluginConfig();
        if (!config.isLifecycleMessages()) return;

        TextChannel channel = getChannel();
        if (channel == null) return;

        MessageEmbed embed = buildLifecycleEmbed(state, reason);
        if (embed == null) return;

        try {
            channel.sendMessageEmbeds(embed).queue(
                    message -> {
                        int cleanupMinutes = config.getLifecycleCleanupMinutes();
                        if (cleanupMinutes > 0) {
                            plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, () -> {
                                try { message.delete().queue(); } catch (Exception ignored) {}
                            }, cleanupMinutes * 60L * 20L);
                        }
                    },
                    error -> plugin.getLogger().log(Level.WARNING, "Failed to send lifecycle message", error)
            );
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to send lifecycle message", e);
        }
    }

    /**
     * Update or create the persistent status embed.
     */
    public void updateStatusEmbed() {
        PluginConfig config = plugin.getPluginConfig();
        if (!config.isStatusEmbed()) return;

        TextChannel channel = getChannel();
        if (channel == null) return;

        MessageEmbed embed = buildStatusEmbed();

        if ("DELETE_AND_REPOST".equals(config.getStatusMessageMode())) {
            if (statusMessageId != null) {
                try {
                    channel.deleteMessageById(statusMessageId).queue(s -> {}, e -> {});
                } catch (Exception ignored) {}
            }
            sendNewStatusMessage(channel, embed);
        } else {
            // EDIT_EXISTING (default)
            if (statusMessageId != null) {
                // Repost ONLY when Discord says the message is gone. Treating every failure as
                // "message missing" made a lost permission, a rate-limit exhaustion or a Discord
                // 5xx post a brand new status embed on every interval, which is exactly the
                // channel spam this class exists to prevent. Everything else is logged and the
                // next interval retries the edit against the same message.
                channel.editMessageEmbedsById(statusMessageId, embed).queue(
                        success -> editFailureReported = false,
                        error -> {
                            if (isUnknownMessage(error)) {
                                plugin.getLogger().info("Status message no longer exists, creating a new one.");
                                sendNewStatusMessage(channel, embed);
                            } else if (!editFailureReported) {
                                // Once per outage, not once per interval.
                                editFailureReported = true;
                                plugin.getLogger().log(Level.WARNING,
                                        "Failed to edit the status embed; keeping the existing message and "
                                                + "retrying on the next interval", error);
                            }
                        }
                );
            } else {
                sendNewStatusMessage(channel, embed);
            }
        }
    }

    private static boolean isUnknownMessage(Throwable error) {
        return error instanceof ErrorResponseException ere
                && ere.getErrorResponse() == ErrorResponse.UNKNOWN_MESSAGE;
    }

    /**
     * Send the status embed as a response to a slash command.
     */
    public void sendStatusToInteraction(SlashCommandInteraction interaction) {
        // Runs on the JDA gateway thread. If building the embed ever fails, acknowledge the
        // interaction anyway so the Discord user does not see a generic "interaction failed".
        try {
            MessageEmbed embed = buildStatusEmbed();
            interaction.replyEmbeds(embed).setEphemeral(false).queue(s -> {}, e -> {});
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to build status embed for /status", e);
            interaction.reply("Status is temporarily unavailable.").setEphemeral(true).queue(s -> {}, err -> {});
        }
    }

    private void sendNewStatusMessage(TextChannel channel, MessageEmbed embed) {
        channel.sendMessageEmbeds(embed).queue(
                message -> {
                    statusMessageId = message.getId();
                    // Persist to local data.yml
                    plugin.getPluginConfig().saveStatusMessageId(statusMessageId);
                },
                error -> plugin.getLogger().log(Level.WARNING, "Failed to send status embed", error)
        );
    }

    /**
     * Build the persistent status embed.
     */
    public MessageEmbed buildStatusEmbed() {
        PluginConfig config = plugin.getPluginConfig();
        LangManager lang = plugin.getLangManager();

        int online = plugin.getStatusCollector().getOnlinePlayers();
        int max = plugin.getStatusCollector().getMaxPlayers();
        double tps = plugin.getStatusCollector().getTps();
        String version = plugin.getStatusCollector().getVersion();
        boolean maintenance = plugin.getMaintenanceProvider().isMaintenanceEnabled();
        String reason = plugin.getMaintenanceProvider().getMaintenanceReason();
        String serverIp = config.getServerIp();

        String title = config.getEmbedTitle();
        String colorStr = config.getEmbedColor();
        String footer = config.getEmbedFooter();

        // Apply placeholders to title/footer
        Map<String, String> placeholders = LangManager.serverPlaceholders(
                serverIp, version, online, max, tps, reason,
                maintenance ? lang.getRaw("discord.embed.value-maintenance") : lang.getRaw("discord.embed.value-online"));
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            title = title.replace("{" + entry.getKey() + "}", entry.getValue());
            footer = footer.replace("{" + entry.getKey() + "}", entry.getValue());
        }

        EmbedBuilder builder = new EmbedBuilder();
        builder.setTitle(clamp(title, MessageEmbed.TITLE_MAX_LENGTH));
        builder.setColor(parseColor(maintenance ? "#FF8C00" : colorStr));
        builder.setTimestamp(Instant.now());
        builder.setFooter(clamp(footer, MessageEmbed.TEXT_MAX_LENGTH));

        // Thumbnail
        String thumb = config.getEmbedThumbnailUrl();
        if (thumb != null && !thumb.isEmpty()) {
            builder.setThumbnail(thumb);
        }

        // Status field
        String statusValue = maintenance
                ? lang.getRaw("discord.embed.value-maintenance")
                : lang.getRaw("discord.embed.value-online");
        builder.addField(lang.getRaw("discord.embed.field-status"), statusValue, true);

        // Players field
        builder.addField(lang.getRaw("discord.embed.field-players"), online + "/" + max, true);

        // TPS field (optional)
        if (config.isShowTps()) {
            builder.addField(lang.getRaw("discord.embed.field-tps"), String.format("%.1f", tps), true);
        }

        // Version field
        builder.addField(lang.getRaw("discord.embed.field-version"), version, true);

        // Server IP field
        builder.addField(lang.getRaw("discord.embed.field-ip"), "`" + serverIp + "`", true);

        // Maintenance fields
        if (maintenance) {
            builder.addField(lang.getRaw("discord.embed.field-maintenance"),
                    lang.getRaw("discord.embed.value-yes"), true);
            String reasonDisplay = (reason != null && !reason.isEmpty())
                    ? reason : lang.getRaw("discord.embed.value-no-reason");
            builder.addField(clamp(lang.getRaw("discord.embed.field-reason"), MessageEmbed.TITLE_MAX_LENGTH),
                    clamp(reasonDisplay, MessageEmbed.VALUE_MAX_LENGTH), false);
        }

        return builder.build();
    }

    /**
     * Build a lifecycle embed for the given state.
     */
    private MessageEmbed buildLifecycleEmbed(LifecycleState state, String reason) {
        PluginConfig config = plugin.getPluginConfig();
        LangManager lang = plugin.getLangManager();

        String key = switch (state) {
            case STARTING -> "starting";
            case READY -> "ready";
            case STOPPING -> "stopping";
            case MAINTENANCE_ON -> "maintenance-on";
            case MAINTENANCE_OFF -> "maintenance-off";
        };

        // Try config.yml templates first, then fall back to lang file
        String title, description, colorStr;

        PluginConfig.TemplateConfig tmpl = config.getTemplates().get(key);
        if (tmpl != null) {
            title = tmpl.title();
            description = tmpl.description();
            colorStr = tmpl.color();
        } else {
            title = lang.getRaw("discord.lifecycle." + key + ".title");
            description = lang.getRaw("discord.lifecycle." + key + ".description");
            colorStr = lang.getRaw("discord.lifecycle." + key + ".color");
        }

        // Replace placeholders
        if (reason != null) {
            description = description.replace("{reason}", reason);
        } else {
            description = description.replace("{reason}", lang.getRaw("discord.embed.value-no-reason"));
        }
        description = description.replace("{server_ip}", config.getServerIp());

        EmbedBuilder builder = new EmbedBuilder();
        builder.setTitle(clamp(title, MessageEmbed.TITLE_MAX_LENGTH));
        builder.setDescription(clamp(description, MessageEmbed.DESCRIPTION_MAX_LENGTH));
        builder.setColor(parseColor(colorStr));
        builder.setTimestamp(Instant.now());

        return builder.build();
    }

    private Color parseColor(String hex) {
        try {
            if (hex == null || hex.isEmpty()) return Color.GREEN;
            hex = hex.replace("#", "");
            return new Color(Integer.parseInt(hex, 16));
        } catch (NumberFormatException e) {
            return Color.GREEN;
        }
    }

    /**
     * Clamp a string to a Discord embed length limit. Discord/JDA reject (throw) any embed part
     * that exceeds these caps — a long config title/footer or a long maintenance reason (which
     * comes from an external plugin / state.yml) would otherwise make {@code EmbedBuilder} throw
     * on the async/JDA thread, silently dropping the status/lifecycle message or leaving a
     * {@code /status} interaction unanswered. Bounding length before the sink keeps us safe.
     */
    private static String clamp(String value, int max) {
        if (value == null) return "";
        if (value.length() <= max) return value;
        if (max <= 1) return value.substring(0, max);
        return value.substring(0, max - 1) + "…";
    }

    private TextChannel getChannel() {
        BotManager botManager = plugin.getBotManager();
        if (botManager == null || botManager.getJda() == null) return null;

        String channelId = plugin.getPluginConfig().getChannelId();
        if (channelId == null || channelId.isEmpty()) return null;

        TextChannel channel = botManager.getJda().getTextChannelById(channelId);
        if (channel == null) {
            // getChannel() is called on every update interval, so an unresolvable ID would
            // otherwise print the same warning every few seconds for the life of the server.
            if (!channelMissingReported) {
                channelMissingReported = true;
                plugin.getLogger().warning("Could not find Discord channel with ID: " + channelId
                        + " - check bot.channelId and that the bot can see the channel.");
            }
        } else {
            channelMissingReported = false;
        }
        return channel;
    }

    public String getStatusMessageId() { return statusMessageId; }
}
