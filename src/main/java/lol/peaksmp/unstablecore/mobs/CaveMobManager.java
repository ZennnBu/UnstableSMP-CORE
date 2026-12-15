package lol.peaksmp.unstablecore.mobs;

import lol.peaksmp.unstablecore.util.Config;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Monster;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.YamlConfiguration;

public final class CaveMobManager implements Listener {
    private final JavaPlugin plugin;
    private final YamlConfiguration cfg;
    public CaveMobManager(JavaPlugin plugin) { this.plugin = plugin; this.cfg = Config.load(plugin); }
    public void register() { Bukkit.getPluginManager().registerEvents(this, plugin); }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent event) {
        if (Config.isDisabledWorld(cfg, event.getLocation().getWorld()) || !cfg.getBoolean("cave-mobs.enabled", true)) return;
        if (!(event.getEntity() instanceof Monster)) return;
        var location = event.getLocation();
        if (location.getBlockY() > cfg.getInt("cave-mobs.max-y", 48)) return;
        if (location.getBlock().getLightFromSky() > 0) return;

        String type = event.getEntityType().name();
        int limit = cfg.getInt("cave-mobs.spawn-limits." + type, -1);
        if (limit < 0) return;

        Chunk chunk = location.getChunk();
        int current = 0;
        for (Entity entity : chunk.getEntities()) {
            if (entity.getType() == event.getEntityType() && entity.isValid()) current++;
        }
        if (current >= limit) event.setCancelled(true);
    }
}
