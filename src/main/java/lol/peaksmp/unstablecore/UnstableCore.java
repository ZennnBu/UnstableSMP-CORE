package lol.peaksmp.unstablecore;

import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class UnstableCore extends JavaPlugin implements Listener {
    private final Map<UUID, Long> combatUntil = new HashMap<>();
    private File dataFile;
    private YamlConfiguration data;
    private File customConfigFile;
    private YamlConfiguration settings;
    private BukkitTask combatCleanup;

    @Override
    public void onEnable() {
        loadCustomConfig();
        loadData();
        Bukkit.getPluginManager().registerEvents(this, this);
        if (getCommand("unstablecore") != null) {
            getCommand("unstablecore").setExecutor((sender, command, label, args) -> {
                if (!sender.hasPermission("unstablecore.admin")) {
                    sender.sendMessage("§cYou do not have permission.");
                    return true;
                }
                if (args.length == 2 && args[0].equalsIgnoreCase("revive")) {
                    Bukkit.getBanList(BanList.Type.NAME).pardon(args[1]);
                    data.set("death-banned." + args[1].toLowerCase(Locale.ROOT), null);
                    saveData();
                    sender.sendMessage("§aRevive processed for " + args[1] + ".");
                    return true;
                }
                sender.sendMessage("§e/uc revive <player>");
                return true;
            });
        }
        combatCleanup = Bukkit.getScheduler().runTaskTimer(this, this::expireCombatTags, 20L, 20L);
        getLogger().info("UnstableSMP-CORE enabled.");
    }

    @Override
    public void onDisable() {
        if (combatCleanup != null) combatCleanup.cancel();
        saveData();
    }

    private void loadCustomConfig() {
        customConfigFile = new File(getDataFolder(), "confin.yml");
        if (!customConfigFile.exists()) {
            getDataFolder().mkdirs();
            saveResource("confin.yml", false);
        }
        settings = YamlConfiguration.loadConfiguration(customConfigFile);
    }

    private void loadData() {
        dataFile = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
    }

    private void saveData() {
        try {
            data.save(dataFile);
        } catch (IOException exception) {
            getLogger().severe("Could not save data.yml: " + exception.getMessage());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (settings.getBoolean("starter-kit.enabled", true)
                && !data.getBoolean("starter-kit-given." + player.getUniqueId())) {
            giveStarterKit(player);
            data.set("starter-kit-given." + player.getUniqueId(), true);
            saveData();
        }
        if (settings.getBoolean("army.tab.enabled", true)) {
            player.setPlayerListHeader(String.join("\n", settings.getStringList("army.tab.header")
                    .stream().map(this::color).toList()));
        }
    }

    private void giveStarterKit(Player player) {
        player.getInventory().addItem(new ItemStack(Material.STONE_SWORD));
        player.getInventory().addItem(new ItemStack(Material.COOKED_BEEF, 6));
        player.getInventory().addItem(new ItemStack(Material.WATER_BUCKET));
        player.getInventory().addItem(new ItemStack(Material.LEATHER_BOOTS));
        player.getInventory().addItem(new ItemStack(Material.GOLDEN_HELMET));
        player.getInventory().addItem(new ItemStack(Material.CHAINMAIL_CHESTPLATE));
        player.getInventory().addItem(new ItemStack(Material.IRON_LEGGINGS));
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !(event.getDamager() instanceof Player attacker)) return;
        if (!settings.getBoolean("combat-log.enabled", true)) return;
        long until = System.currentTimeMillis() + parseDuration(settings.getString("combat-log.combat-tag-duration", "15s"));
        combatUntil.put(victim.getUniqueId(), until);
        combatUntil.put(attacker.getUniqueId(), until);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Long until = combatUntil.remove(player.getUniqueId());
        if (until != null && until > System.currentTimeMillis()
                && settings.getBoolean("combat-log.punish-on-logout", true)) {
            long duration = parseDuration(settings.getString("combat-log.ban-duration", "2h"));
            Instant expires = Instant.now().plusMillis(duration);
            Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(),
                    "Combat logging", java.util.Date.from(expires), "UnstableSMP-CORE");
            data.set("combat-bans." + player.getName().toLowerCase(Locale.ROOT), expires.toString());
            saveData();
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!settings.getBoolean("death-ban.enabled", true)) return;
        String durationText = settings.getString("death-ban.player-durations." + player.getName(),
                settings.getString("death-ban.default-duration", "permanent"));
        if (durationText.equalsIgnoreCase("permanent")) {
            Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(),
                    "Eliminated from UnstableSMP", null, "UnstableSMP-CORE");
            data.set("death-banned." + player.getName().toLowerCase(Locale.ROOT), true);
        } else {
            long millis = parseDuration(durationText);
            Instant expires = Instant.now().plusMillis(millis);
            Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(),
                    "Eliminated from UnstableSMP", java.util.Date.from(expires), "UnstableSMP-CORE");
            data.set("death-banned." + player.getName().toLowerCase(Locale.ROOT), expires.toString());
        }
        saveData();
    }

    private void expireCombatTags() {
        long now = System.currentTimeMillis();
        combatUntil.entrySet().removeIf(entry -> entry.getValue() <= now);
    }

    private long parseDuration(String input) {
        if (input == null || input.isBlank()) return Duration.ofHours(2).toMillis();
        String value = input.trim().toLowerCase(Locale.ROOT);
        try {
            if (value.endsWith("m")) return Long.parseLong(value.substring(0, value.length() - 1)) * 60_000L;
            if (value.endsWith("h")) return Long.parseLong(value.substring(0, value.length() - 1)) * 3_600_000L;
            if (value.endsWith("d")) return Long.parseLong(value.substring(0, value.length() - 1)) * 86_400_000L;
        } catch (NumberFormatException ignored) {
            getLogger().warning("Invalid duration: " + input);
        }
        return Duration.ofHours(2).toMillis();
    }

    private String color(String text) {
        return text == null ? "" : text.replace('&', '§');
    }
}
