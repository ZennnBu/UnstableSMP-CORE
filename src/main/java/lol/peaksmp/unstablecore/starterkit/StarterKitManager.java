package lol.peaksmp.unstablecore.starterkit;
import lol.peaksmp.unstablecore.util.Config;import org.bukkit.*;import org.bukkit.entity.Player;import org.bukkit.event.*;import org.bukkit.event.player.PlayerJoinEvent;import org.bukkit.inventory.ItemStack;import org.bukkit.plugin.java.JavaPlugin;import java.io.*;import java.util.*;
public final class StarterKitManager implements Listener {
 private final JavaPlugin plugin;private final Set<UUID> given=new HashSet<>();private final File file;private final org.bukkit.configuration.file.YamlConfiguration cfg;
 public StarterKitManager(JavaPlugin p){plugin=p;cfg=Config.load(p);file=new File(p.getDataFolder(),"starter-kit-data.yml");var d=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);for(String s:d.getStringList("given"))try{given.add(UUID.fromString(s));}catch(Exception ignored){}}
 public void register(){Bukkit.getPluginManager().registerEvents(this,plugin);}
 @EventHandler public void join(PlayerJoinEvent e){Player p=e.getPlayer();if(Config.isDisabledWorld(cfg,p.getWorld())||!cfg.getBoolean("starter-kit.enabled",true)||given.contains(p.getUniqueId()))return;ItemStack[] items={new ItemStack(Material.STONE_SWORD),new ItemStack(Material.COOKED_BEEF,6),new ItemStack(Material.WATER_BUCKET),new ItemStack(Material.LEATHER_BOOTS),new ItemStack(Material.GOLDEN_HELMET),new ItemStack(Material.CHAINMAIL_CHESTPLATE),new ItemStack(Material.IRON_LEGGINGS)};for(ItemStack i:items)p.getInventory().addItem(i);given.add(p.getUniqueId());save();}
 private void save(){var d=new org.bukkit.configuration.file.YamlConfiguration();d.set("given",given.stream().map(UUID::toString).toList());try{d.save(file);}catch(IOException ex){plugin.getLogger().warning("Could not save starter kit data: "+ex.getMessage());}}
}
