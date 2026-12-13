package lol.peaksmp.unstablecore.death;

import lol.peaksmp.unstablecore.util.Config;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ResourcePackManager implements Listener {
    private final JavaPlugin plugin;
    private final org.bukkit.configuration.file.YamlConfiguration cfg;
    public ResourcePackManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.cfg = Config.load(plugin);
    }
    public void register() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        String url = cfg.getString("resource-pack.url", "").trim();
        if (url.isEmpty()) return;
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) player.setResourcePack(url);
        }, 40L);
    }
}
