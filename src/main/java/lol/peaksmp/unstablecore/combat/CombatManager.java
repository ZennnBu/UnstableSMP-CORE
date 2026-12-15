package lol.peaksmp.unstablecore.combat;
import lol.peaksmp.unstablecore.util.Config;
import org.bukkit.BanList;import org.bukkit.Bukkit;import org.bukkit.entity.Player;import org.bukkit.event.*;import org.bukkit.event.entity.EntityDamageByEntityEvent;import org.bukkit.event.player.PlayerQuitEvent;import org.bukkit.plugin.java.JavaPlugin;
import java.time.Instant;import java.util.*;
public final class CombatManager implements Listener {
 private final JavaPlugin plugin; private final Map<UUID,Long> tagged=new HashMap<>(); private final org.bukkit.configuration.file.YamlConfiguration cfg;
 public CombatManager(JavaPlugin p){plugin=p;cfg=Config.load(p);}
 public void register(){Bukkit.getPluginManager().registerEvents(this,plugin);}
 @EventHandler public void hit(EntityDamageByEntityEvent e){if(!(e.getEntity() instanceof Player v)||!(e.getDamager() instanceof Player a)||Config.isDisabledWorld(cfg, v.getWorld())||Config.isDisabledWorld(cfg, a.getWorld())||!cfg.getBoolean("combat-log.enabled",true))return;long end=System.currentTimeMillis()+Config.duration(cfg.getString("combat-log.combat-tag-duration","15s"),15000);tagged.put(v.getUniqueId(),end);tagged.put(a.getUniqueId(),end);}
 @EventHandler public void quit(PlayerQuitEvent e){Player p=e.getPlayer();Long end=tagged.remove(p.getUniqueId());if(Config.isDisabledWorld(cfg,p.getWorld()))return;if(end==null||end<System.currentTimeMillis()||!cfg.getBoolean("combat-log.punish-on-logout",true))return;long ms=Config.duration(cfg.getString("combat-log.ban-duration","2h"),7200000);Date expiry=ms==Long.MAX_VALUE?null:Date.from(Instant.now().plusMillis(ms));Bukkit.getBanList(BanList.Type.NAME).addBan(p.getName(),"Combat logging",expiry,"UnstableSMP-CORE");}
}
