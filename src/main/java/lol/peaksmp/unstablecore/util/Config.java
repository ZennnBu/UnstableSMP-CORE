package lol.peaksmp.unstablecore.util;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
public final class Config {
 private Config() {}
 public static YamlConfiguration load(JavaPlugin plugin) {
  File file=new File(plugin.getDataFolder(), "confin.yml");
  if(!file.exists()) { plugin.getDataFolder().mkdirs(); plugin.saveResource("confin.yml", false); }
  return YamlConfiguration.loadConfiguration(file);
 }
 public static boolean isDisabledWorld(YamlConfiguration cfg, org.bukkit.World world) { return world != null && cfg.getStringList("disable-worlds").stream().anyMatch(name -> name.equalsIgnoreCase(world.getName())); }
 public static String color(String s) { return s==null ? "" : s.replace('&','§'); }
 public static long duration(String raw,long fallback) {
  if(raw==null)return fallback; String s=raw.trim().toLowerCase();
  try { if(s.equals("permanent")) return Long.MAX_VALUE; long n=Long.parseLong(s.substring(0,s.length()-1));
   return switch(s.substring(s.length()-1)){case "s"->n*1000;case "m"->n*60000;case "h"->n*3600000;case "d"->n*86400000;default->fallback;};
  } catch(Exception e){return fallback;}
 }
}
