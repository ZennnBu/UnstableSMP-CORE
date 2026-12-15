package lol.peaksmp.unstablecore.death;

import lol.peaksmp.unstablecore.util.Config;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.SoundCategory;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.time.Instant;
import java.util.Date;

public final class DeathManager implements Listener, CommandExecutor {
    private final JavaPlugin plugin;
    private final org.bukkit.configuration.file.YamlConfiguration cfg;
    public DeathManager(JavaPlugin plugin) { this.plugin = plugin; this.cfg = Config.load(plugin); }
    public void register() { Bukkit.getPluginManager().registerEvents(this, plugin); }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (Config.isDisabledWorld(cfg, event.getEntity().getWorld()) || !cfg.getBoolean("death-ban.enabled", true)) return;
        Player dead = event.getEntity();
        String name = dead.getName();
        String raw = cfg.getString("death-ban.player-durations." + name,
                cfg.getString("death-ban.default-duration", "permanent"));
        long ms = Config.duration(raw, Long.MAX_VALUE);
        Date expiry = ms == Long.MAX_VALUE ? null : Date.from(Instant.now().plusMillis(ms));
        Bukkit.getBanList(BanList.Type.NAME).addBan(name, "Eliminated from UnstableSMP", expiry, "UnstableSMP-CORE");

        if (!cfg.getBoolean("death-sound.enabled", true)) return;
        int radius = Math.max(0, cfg.getInt("death-sound.radius", 250));
        String soundKey = cfg.getString("death-sound.sound-key", "unstablesmp:death");
        double radiusSquared = radius * (double) radius;
        for (Player viewer : dead.getWorld().getPlayers()) {
            if (viewer.getLocation().distanceSquared(dead.getLocation()) <= radiusSquared) {
                viewer.playSound(dead.getLocation(), soundKey, SoundCategory.MASTER, 1.0f, 1.0f);
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("revive")) {
            if (!sender.hasPermission("unstablecore.admin")) {
                sender.sendMessage("§cNo permission.");
                return true;
            }
            Bukkit.getBanList(BanList.Type.NAME).pardon(args[1]);
            sender.sendMessage("§aRevived/unbanned " + args[1]);
            return true;
        }
        sender.sendMessage("§e/uc revive <player>");
        return true;
    }
}
