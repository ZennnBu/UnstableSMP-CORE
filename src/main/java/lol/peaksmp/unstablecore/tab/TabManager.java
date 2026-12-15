package lol.peaksmp.unstablecore.tab;

import lol.peaksmp.unstablecore.army.ArmyManager;
import lol.peaksmp.unstablecore.util.Config;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;

public final class TabManager {
    private final JavaPlugin plugin;
    private final ArmyManager army;
    private final org.bukkit.configuration.file.YamlConfiguration cfg;
    public TabManager(JavaPlugin plugin, ArmyManager army) {
        this.plugin = plugin; this.army = army; this.cfg = Config.load(plugin);
    }
    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int order = 0;
            for (Player p : Bukkit.getOnlinePlayers().stream()
                    .sorted((a,b) -> {
                        boolean al = army.isLeader(a), bl = army.isLeader(b);
                        if (al != bl) return al ? -1 : 1;
                        return a.getName().compareToIgnoreCase(b.getName());
                    }).toList()) {
                if (Config.isDisabledWorld(cfg, p.getWorld())) { p.setPlayerListName(p.getName()); continue; }\n                p.setPlayerListHeader(String.join("\n", cfg.getStringList("army.tab.header").stream().map(Config::color).toList()));
                p.setPlayerListFooter("");
                String prefix = army.prefix(p);
                p.setPlayerListName((prefix.isBlank() ? "" : prefix + " ") + p.getName());
                p.setPlayerListOrder(order++);
            }
        }, 1L, 20L);
        if (cfg.getBoolean("army.belowname.enabled", true)) {
            Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
                Objective objective = board.getObjective("uc_health");
                if (objective == null) objective = board.registerNewObjective("uc_health", Criteria.DUMMY,
                        Config.color(cfg.getString("army.belowname.display", "&c❤")));
                objective.setDisplayName(Config.color(cfg.getString("army.belowname.display", "&c❤")));
                objective.setDisplaySlot(DisplaySlot.BELOW_NAME);
                for (Player p : Bukkit.getOnlinePlayers()) { if (!Config.isDisabledWorld(cfg, p.getWorld())) objective.getScore(p.getName()).setScore((int)Math.ceil(p.getHealth())); else objective.getScore(p.getName()).setScore(0); }
            }, 1L, Math.max(1L, cfg.getLong("army.belowname.update-interval-ticks", 5L)));
        }
    }
}
