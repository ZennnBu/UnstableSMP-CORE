package lol.peaksmp.unstablecore.mobs;
import lol.peaksmp.unstablecore.util.Config;import org.bukkit.*;import org.bukkit.entity.*;import org.bukkit.event.*;import org.bukkit.event.entity.CreatureSpawnEvent;import org.bukkit.plugin.java.JavaPlugin;import java.util.*;
public final class CaveMobManager implements Listener {
 private final JavaPlugin plugin;private final org.bukkit.configuration.file.YamlConfiguration cfg;private final Map<String,Integer> counts=new HashMap<>();
 public CaveMobManager(JavaPlugin p){plugin=p;cfg=Config.load(p);}
 public void register(){Bukkit.getPluginManager().registerEvents(this,plugin);}
 @EventHandler public void spawn(CreatureSpawnEvent e){if(!cfg.getBoolean("cave-mobs.enabled",true)||!(e.getEntity() instanceof Monster)||e.getLocation().getBlockY()>cfg.getInt("cave-mobs.max-y",48))return;String type=e.getEntityType().name();int limit=cfg.getInt("cave-mobs.spawn-limits."+type,-1);if(limit<0)return;String key=e.getLocation().getChunk().getWorld().getName()+":"+e.getLocation().getChunk().getX()+":"+e.getLocation().getChunk().getZ()+":"+type;int count=(int)e.getLocation().getChunk().getEntities().length;if(count>=limit)e.setCancelled(true);}
}
