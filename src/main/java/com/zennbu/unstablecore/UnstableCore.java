package com.zennbu.unstablecore;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.*;

public final class UnstableCore extends JavaPlugin implements Listener {
    private final Map<UUID, Long> combatTags = new HashMap<>();
    private final Map<UUID, Long> deathBans = new HashMap<>();
    private final Map<UUID, String> armies = new HashMap<>();
    private final Map<String, UUID> leaders = new HashMap<>();
    private File bansFile;
    private YamlConfiguration bans;
    private static final String MENU_TITLE = "§8Choose your Army";

    @Override
    public void onEnable() {
        saveResource("confin.yml", false);
        loadBanData();
        Bukkit.getPluginManager().registerEvents(this, this);
        new BukkitRunnable() {
            @Override public void run() {
                long now = System.currentTimeMillis();
                combatTags.entrySet().removeIf(e -> e.getValue() <= now);
            }
        }.runTaskTimer(this, 20L, 20L);
        getLogger().info("UnstableSMP-CORE enabled for Paper 26.1+.");
    }

    @Override
    public void onDisable() {
        saveBanData();
    }

    private void loadBanData() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        bansFile = new File(getDataFolder(), "bans.yml");
        bans = YamlConfiguration.loadConfiguration(bansFile);
        ConfigurationSection section = bans.getConfigurationSection("bans");
        if (section != null) for (String key : section.getKeys(false)) {
            long expiry = bans.getLong("bans." + key, -1L);
            try { deathBans.put(UUID.fromString(key), expiry); } catch (IllegalArgumentException ignored) { }
        }
    }

    private void saveBanData() {
        if (bans == null) return;
        for (Map.Entry<UUID, Long> entry : deathBans.entrySet())
            bans.set("bans." + entry.getKey(), entry.getValue());
        try { bans.save(bansFile); } catch (IOException ex) { getLogger().severe("Could not save bans.yml: " + ex.getMessage()); }
    }

    private String color(String text) { return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text); }

    private long durationMillis(String value) {
        if (value == null || value.equalsIgnoreCase("permanent")) return -1L;
        String v = value.trim().toLowerCase(Locale.ROOT);
        try {
            long amount = Long.parseLong(v.substring(0, v.length() - 1));
            return switch (v.charAt(v.length() - 1)) {
                case 's' -> amount * 1000L;
                case 'm' -> amount * 60_000L;
                case 'h' -> amount * 3_600_000L;
                case 'd' -> amount * 86_400_000L;
                default -> -1L;
            };
        } catch (Exception ex) { return -1L; }
    }

    private long configuredBanDuration(Player player, String path) {
        String configured = getConfigValue(path, "permanent");
        return durationMillis(configured);
    }

    private String getConfigValue(String path, String fallback) {
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "confin.yml"));
        return cfg.getString(path, fallback);
    }

    private void applyDeathBan(Player player, String duration) {
        long millis = durationMillis(duration);
        long expiry = millis < 0 ? -1L : System.currentTimeMillis() + millis;
        deathBans.put(player.getUniqueId(), expiry);
        saveBanData();
        Bukkit.getScheduler().runTask(this, () -> player.kickPlayer(color("&4&lUNSTABLE SMP\n&cYou have been eliminated.")));
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "confin.yml"));
        if (cfg.getBoolean("death-sound.enabled", true)) {
            int radius = cfg.getInt("death-sound.radius", 250);
            String raw = cfg.getString("death-sound.sound", "entity.wither.death").toUpperCase(Locale.ROOT).replace('.', '_');
            try {
                Sound sound = Sound.valueOf(raw);
                float volume = (float) cfg.getDouble("death-sound.volume", 4.0);
                float pitch = (float) cfg.getDouble("death-sound.pitch", 1.0);
                for (Player nearby : player.getWorld().getPlayers())
                    if (nearby.getLocation().distanceSquared(player.getLocation()) <= (double) radius * radius)
                        nearby.playSound(player.getLocation(), sound, volume, pitch);
            } catch (IllegalArgumentException ex) {
                getLogger().warning("Invalid death sound in confin.yml: " + raw);
            }
        }
        if (!cfg.getBoolean("death-ban.enabled", true) || player.hasPermission("unstablecore.bypass.deathban")) return;
        String duration = cfg.getString("death-ban.player-durations." + player.getName(),
                cfg.getString("death-ban.default-duration", "permanent"));
        applyDeathBan(player, duration);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Long expiry = deathBans.get(player.getUniqueId());
        if (expiry != null) {
            if (expiry == -1L || expiry > System.currentTimeMillis()) {
                Bukkit.getScheduler().runTask(this, () -> player.kickPlayer(color("&4&lUNSTABLE SMP\n&cYou are still eliminated.")));
                return;
            }
            deathBans.remove(player.getUniqueId());
            saveBanData();
        }
        if (!player.hasPlayedBefore()) giveStarterKit(player);
    }

    private void giveStarterKit(Player player) {
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "confin.yml"));
        if (!cfg.getBoolean("starter-kit.enabled", true)) return;
        for (String entry : cfg.getStringList("starter-kit.items")) {
            String[] split = entry.split(":");
            Material material = Material.matchMaterial(split[0].trim());
            if (material == null) continue;
            int amount = split.length > 1 ? parseInt(split[1], 1) : 1;
            player.getInventory().addItem(new ItemStack(material, Math.max(1, amount)));
        }
    }

    private int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value); } catch (NumberFormatException ex) { return fallback; }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player attacker = event.getDamager() instanceof Player p ? p : null;
        if (attacker == null && event.getDamager() instanceof org.bukkit.entity.Projectile projectile
                && projectile.getShooter() instanceof Player p) attacker = p;
        if (attacker == null || attacker.equals(victim)) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "confin.yml"));
        if (!cfg.getBoolean("combat-log.enabled", true)) return;
        long until = System.currentTimeMillis() + cfg.getLong("combat-log.tag-seconds", 15) * 1000L;
        combatTags.put(victim.getUniqueId(), until);
        combatTags.put(attacker.getUniqueId(), until);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Long until = combatTags.remove(player.getUniqueId());
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "confin.yml"));
        if (until != null && until > System.currentTimeMillis()
                && cfg.getBoolean("combat-log.enabled", true)
                && cfg.getBoolean("combat-log.punish-on-logout", true)
                && !player.hasPermission("unstablecore.bypass.combatlog")) {
            applyDeathBan(player, cfg.getString("combat-log.ban-duration", "2h"));
            player.setHealth(0.0);
        }
    }

    @EventHandler
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!event.getSpawnReason().equals(CreatureSpawnEvent.SpawnReason.NATURAL)) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "confin.yml"));
        if (!cfg.getBoolean("cave-mobs.enabled", true)) return;
        if (event.getLocation().getBlockY() > cfg.getInt("cave-mobs.max-y", 48)) return;
        String key = event.getEntityType().name();
        ConfigurationSection limits = cfg.getConfigurationSection("cave-mobs.spawn-limits");
        if (limits == null || !limits.contains(key)) return;
        int limit = limits.getInt(key);
        int radius = Math.max(8, cfg.getInt("cave-mobs.radius", 32));
        long count = event.getLocation().getWorld().getNearbyEntities(event.getLocation(), radius, radius, radius)
                .stream().filter(e -> e.getType() == event.getEntityType()).count();
        if (count >= limit) event.setCancelled(true);
    }

    private void openArmyMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, color(getConfigValue("army.gui-title", "&8Choose your Army")));
        addArmyItem(inv, 11, Material.GRASS_BLOCK, "&aOverworld Army", "overworld");
        addArmyItem(inv, 13, Material.NETHERRACK, "&cNether Army", "nether");
        addArmyItem(inv, 15, Material.END_STONE, "&5End Army", "end");
        player.openInventory(inv);
    }

    private void addArmyItem(Inventory inv, int slot, Material material, String name, String army) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(color(name));
        meta.setLore(List.of(color("&7Click to join this army"), color("&8" + army)));
        item.setItemMeta(meta);
        inv.setItem(slot, item);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!ChatColor.stripColor(event.getView().getTitle()).equalsIgnoreCase("Choose your Army")) return;
        event.setCancelled(true);
        ItemStack item = event.getCurrentItem();
        if (item == null || !item.hasItemMeta() || item.getItemMeta().getLore() == null) return;
        String key = ChatColor.stripColor(item.getItemMeta().getLore().get(1)).toLowerCase(Locale.ROOT);
        if (!Set.of("overworld", "nether", "end").contains(key)) return;
        armies.put(player.getUniqueId(), key);
        player.sendMessage(color("&aYou joined the " + key + " army."));
        player.closeInventory();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("army")) {
            if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
            if (args.length == 0) { openArmyMenu(player); return true; }
            if (!sender.hasPermission("unstablecore.admin")) { sender.sendMessage(color("&cNo permission.")); return true; }
            if (args.length == 4 && args[1].equalsIgnoreCase("leader") && args[2].equalsIgnoreCase("set")) {
                String army = args[0].equalsIgnoreCase("over") ? "overworld" : args[0].toLowerCase(Locale.ROOT);
                if (!Set.of("overworld", "nether", "end").contains(army)) { sender.sendMessage(color("&cUse over, nether or end.")); return true; }
                Player target = Bukkit.getPlayerExact(args[3]);
                if (target == null) { sender.sendMessage(color("&cPlayer must be online for this initial build.")); return true; }
                leaders.put(army, target.getUniqueId());
                armies.put(target.getUniqueId(), army);
                sender.sendMessage(color("&a" + target.getName() + " is now the " + army + " leader."));
                return true;
            }
            sender.sendMessage(color("&e/army &7| &e/army <over|nether|end> leader set <player>"));
            return true;
        }
        if (command.getName().equalsIgnoreCase("uc")) {
            if (!sender.hasPermission("unstablecore.admin")) { sender.sendMessage(color("&cNo permission.")); return true; }
            if (args.length == 0) { sender.sendMessage(color("&e/uc <revive|baninfo|reload>")); return true; }
            if (args[0].equalsIgnoreCase("revive") && args.length >= 2) {
                Player target = Bukkit.getPlayerExact(args[1]);
                UUID id = target != null ? target.getUniqueId() : Bukkit.getOfflinePlayer(args[1]).getUniqueId();
                deathBans.remove(id); saveBanData();
                sender.sendMessage(color("&aRevived/unbanned " + args[1] + "."));
                if (target != null) target.sendMessage(color("&aYou have been revived by an admin."));
                return true;
            }
            if (args[0].equalsIgnoreCase("baninfo") && args.length >= 2) {
                UUID id = Bukkit.getOfflinePlayer(args[1]).getUniqueId();
                Long expiry = deathBans.get(id);
                sender.sendMessage(expiry == null ? color("&aNot death-banned.")
                        : expiry == -1L ? color("&cPermanent death ban.")
                        : color("&eBan expires in " + Duration.ofMillis(Math.max(0, expiry - System.currentTimeMillis()))));
                return true;
            }
            if (args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                sender.sendMessage(color("&aUse server restart to reload confin.yml in this initial build."));
                return true;
            }
        }
        return false;
    }
}
