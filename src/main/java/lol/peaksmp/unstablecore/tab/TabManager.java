package lol.peaksmp.unstablecore.tab;
import lol.peaksmp.unstablecore.army.ArmyManager;import lol.peaksmp.unstablecore.util.Config;import org.bukkit.*;import org.bukkit.entity.Player;import org.bukkit.plugin.java.JavaPlugin;import org.bukkit.scoreboard.*;
public final class TabManager {
 private final JavaPlugin plugin;private final ArmyManager army;private final org.bukkit.configuration.file.YamlConfiguration cfg;
 public TabManager(JavaPlugin p,ArmyManager a){plugin=p;army=a;cfg=Config.load(p);}
 public void start(){Bukkit.getScheduler().runTaskTimer(plugin,()->{for(Player p:Bukkit.getOnlinePlayers()){p.setPlayerListHeader(String.join("\n",cfg.getStringList("army.tab.header").stream().map(Config::color).toList()));p.setPlayerListFooter("");p.setPlayerListName(army.prefix(p)+ " "+p.getName());}},1L,20L);if(cfg.getBoolean("army.belowname.enabled",true))Bukkit.getScheduler().runTaskTimer(plugin,()->{Scoreboard board=Bukkit.getScoreboardManager().getMainScoreboard();Objective obj=board.getObjective("uc_health");if(obj==null)obj=board.registerNewObjective("uc_health",Criteria.DUMMY,Config.color(cfg.getString("army.belowname.format","&f{health} &c❤")));obj.setDisplaySlot(DisplaySlot.BELOW_NAME);for(Player p:Bukkit.getOnlinePlayers())obj.getScore(p.getName()).setScore((int)Math.ceil(p.getHealth()));},1L,cfg.getLong("army.belowname.update-interval-ticks",5));}
}
