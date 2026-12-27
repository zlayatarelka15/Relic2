package me.nymbus.relics;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class RelicCommand implements TabExecutor {

    private final RelicsPlugin plugin;

    RelicCommand(RelicsPlugin plugin) {
        this.plugin = plugin;
    }

    private void say(CommandSender to, String text) {
        to.sendMessage(RelicsPlugin.color("&8[&bNymbusRelics&8] &7" + text));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "give" -> {
                Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : null;
                Relic relic = args.length > 2 ? Relic.byId(args[2]) : null;
                if (target == null || relic == null) {
                    say(sender, "/relic give <ник> <id>. ID: &f"
                            + String.join(", ", Arrays.stream(Relic.values()).map(Relic::id).toList()));
                    return true;
                }
                target.getInventory().addItem(plugin.createItem(relic)).values()
                        .forEach(rest -> target.getWorld().dropItem(target.getLocation(), rest));
                say(sender, "Выдано: " + relic.title);
            }
            case "on", "off" -> {
                plugin.enabled = sub.equals("on");
                Bukkit.getOnlinePlayers().forEach(plugin::update);
                say(sender, plugin.enabled ? "&aЭффекты включены." : "&cЭффекты выключены (до /relic on).");
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.loadSettings();
                say(sender, "&aКонфиг перезагружен.");
            }
            default -> say(sender, "/relic give|on|off|reload");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) options.addAll(List.of("give", "on", "off", "reload"));
        else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            for (Relic r : Relic.values()) options.add(r.id());
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(prefix));
        return options;
    }
}
