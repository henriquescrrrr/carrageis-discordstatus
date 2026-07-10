package pt.henrique.discordStatus.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import pt.henrique.discordStatus.DiscordStatus;
import pt.henrique.discordStatus.discord.LifecycleState;
import pt.henrique.discordStatus.i18n.LangManager;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Handles /discordstatus commands (reload, status, test).
 */
public class DiscordStatusCommand implements CommandExecutor, TabCompleter {

    private final DiscordStatus plugin;
    private static final List<String> SUBCOMMANDS = Arrays.asList("reload", "status", "test");

    public DiscordStatusCommand(DiscordStatus plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        LangManager lang = plugin.getLangManager();

        if (!sender.hasPermission("discordstatus.admin")) {
            sender.sendMessage(lang.get("commands.no-permission"));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(lang.get("commands.usage"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> handleReload(sender);
            case "status" -> handleStatus(sender);
            case "test" -> handleTest(sender);
            default -> sender.sendMessage(lang.get("commands.unknown"));
        }

        return true;
    }

    private void handleReload(CommandSender sender) {
        LangManager lang = plugin.getLangManager();
        sender.sendMessage(lang.getPrefix() + lang.get("commands.reloading"));
        plugin.reload();
        sender.sendMessage(lang.get("commands.reload-success"));
    }

    private void handleStatus(CommandSender sender) {
        LangManager lang = plugin.getLangManager();

        if (plugin.getBotManager() == null || !plugin.getBotManager().isConnected()) {
            sender.sendMessage(lang.getPrefix() + lang.get("commands.bot-not-connected"));
            return;
        }

        plugin.getEmbedManager().updateStatusEmbed();
        sender.sendMessage(lang.get("commands.status-sent"));
    }

    private void handleTest(CommandSender sender) {
        LangManager lang = plugin.getLangManager();

        if (plugin.getBotManager() == null || !plugin.getBotManager().isConnected()) {
            sender.sendMessage(lang.getPrefix() + lang.get("commands.bot-not-connected"));
            return;
        }

        plugin.getEmbedManager().sendLifecycleMessage(LifecycleState.READY, null);
        sender.sendMessage(lang.get("commands.test-sent"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return SUBCOMMANDS.stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return Collections.emptyList();
    }
}
