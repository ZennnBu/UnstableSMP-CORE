package lol.peaksmp.unstablecore.death;
import lol.peaksmp.unstablecore.util.Config;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.time.Instant;
import java.util.Date;

public final class DeathManager implements Listener, CommandExecutor {
 private final JavaPlugin plugin; private final org.bukkit.configuration.file.YamlConfiguration cfg;
 public DeathManager(JavaPlugin p){plugin=p;cfg=Config.load(p);}
 public void register(){Bukkit.getPluginManager().registerEvents(this,plugin);}
 @EventHandler public void onDeath(PlayerDeathEvent e){
  if(!cfg.getBoolean("death-ban.enabled",true))return;
  String name=e.getEntity().getName(); String raw=cfg.getString("death-ban.player-durations."+name,cfg.getString("death-ban.default-duration","permanent"));
  long ms=Config.duration(raw,Long.MAX_VALUE); Date expiry=ms==Long.MAX_VALUE?null:Date.from(Instant.now().plusMillis(ms));
  Bukkit.getBanList(BanList.Type.NAME).addBan(name,"Eliminated from UnstableSMP",expiry,"UnstableSMP-CORE");
  int radius=cfg.getInt("death-sound.radius",250);
  if(cfg.getBoolean("death-sound.enabled",true)) for(Player p:e.getEntity().getWorld().getPlayers()) if(p.getLocation().distanceSquared(e.getEntity().getLocation())<=radius*(double)radius) p.playSound(e.getEntity().getLocation(),org.bukkit.Sound.ENTITY_WITHER_DEATH,1f,1f);
 }
 @Override public boolean onCommand(CommandSender s,Command c,String l,String[] a){
  if(a.length==2&&a[0].equalsIgnoreCase("revive")){if(!s.hasPermission("unstablecore.admin")){s.sendMessage("§cNo permission.");return true;} Bukkit.getBanList(BanList.Type.NAME).pardon(a[1]);s.sendMessage("§aRevived/unbanned "+a[1]);return true;}
  s.sendMessage("§e/uc revive <player>");return true;
 }
}
