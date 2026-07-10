package pt.henrique.discordStatus.discord;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.messages.MessageRequest;
import pt.henrique.discordStatus.DiscordStatus;
import pt.henrique.discordStatus.config.PluginConfig;
import pt.henrique.discordStatus.i18n.LangManager;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Manages the JDA Discord bot lifecycle.
 */
public class BotManager extends ListenerAdapter {

    private final DiscordStatus plugin;
    private volatile JDA jda;
    private volatile boolean connected = false;

    public BotManager(DiscordStatus plugin) {
        this.plugin = plugin;
    }

    /**
     * Start the Discord bot with the given token.
     */
    public CompletableFuture<Void> start(String token) {
        return CompletableFuture.runAsync(() -> {
            try {
                plugin.getLogger().info(plugin.getLangManager().getRaw("console.bot-starting"));

                // Defence-in-depth: globally forbid the bot from resolving ANY mention. Even though
                // embeds never ping, this guarantees that any future plain-content message can never
                // ping @everyone/@here/roles/users if a maintenance reason or template contained one.
                MessageRequest.setDefaultMentions(java.util.EnumSet.noneOf(Message.MentionType.class));

                // Least privilege: this bot only sends embeds + handles the /status slash command.
                // It never reads message content or reactions, so it requests NO gateway intents
                // (and therefore needs no privileged "Message Content Intent").
                jda = JDABuilder.createLight(token, java.util.Collections.<GatewayIntent>emptyList())
                        .setStatus(OnlineStatus.IDLE)
                        .setActivity(Activity.playing(
                                plugin.getLangManager().getRaw("discord.presence.starting")))
                        .addEventListeners(this)
                        .build();

                jda.awaitReady();
                connected = true;

                // Register slash commands
                jda.updateCommands().addCommands(
                        Commands.slash("status", "Show the Minecraft server status")
                ).queue();

                plugin.getLogger().info(plugin.getLangManager().getRaw("console.bot-connected",
                        "{bot_name}", jda.getSelfUser().getName()));

            } catch (Exception e) {
                connected = false;
                plugin.getLogger().log(Level.SEVERE,
                        plugin.getLangManager().getRaw("console.bot-error",
                                "{error}", e.getMessage()), e);
            }
        });
    }

    /**
     * Stop the Discord bot gracefully, sending shutdown message first.
     */
    public void stop() {
        if (jda != null && connected) {
            try {
                // Send shutdown lifecycle message synchronously
                plugin.getEmbedManager().sendLifecycleMessage(LifecycleState.STOPPING, null);

                jda.getPresence().setStatus(OnlineStatus.DO_NOT_DISTURB);

                // Brief pause to let the message send
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        shutdown();
    }

    /**
     * Shutdown JDA without sending any messages.
     */
    public void shutdown() {
        if (jda != null) {
            try {
                jda.shutdown();
                if (!jda.awaitShutdown(java.time.Duration.ofSeconds(5))) {
                    jda.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                jda.shutdownNow();
            }
            connected = false;
            jda = null;
            plugin.getLogger().info(plugin.getLangManager().getRaw("console.bot-disconnected"));
        }
    }

    /**
     * Update the bot's Discord presence/activity.
     */
    public void updatePresence() {
        if (jda == null || !connected) return;

        PluginConfig config = plugin.getPluginConfig();
        LangManager lang = plugin.getLangManager();

        boolean maintenance = plugin.getMaintenanceProvider().isMaintenanceEnabled();

        String activityText;
        if (maintenance) {
            activityText = lang.getRaw("discord.presence.maintenance");
        } else {
            int online = plugin.getStatusCollector().getOnlinePlayers();
            int max = plugin.getStatusCollector().getMaxPlayers();
            double tps = plugin.getStatusCollector().getTps();

            activityText = config.getPresenceTemplate();

            Map<String, String> placeholders = LangManager.serverPlaceholders(
                    config.getServerIp(),
                    plugin.getStatusCollector().getVersion(),
                    online, max, tps, "", "");
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                activityText = activityText.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }

        jda.getPresence().setPresence(
                maintenance ? OnlineStatus.IDLE : OnlineStatus.ONLINE,
                Activity.playing(activityText)
        );
    }

    @Override
    public void onReady(ReadyEvent event) {
        plugin.getLogger().info("Discord bot ready in " + event.getGuildTotalCount() + " guilds.");
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if ("status".equals(event.getName())) {
            plugin.getEmbedManager().sendStatusToInteraction(event);
        }
    }

    public JDA getJda() { return jda; }
    public boolean isConnected() { return connected; }
}
