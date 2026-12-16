package lol.peaksmp.unstablecore.army;

import lol.peaksmp.unstablecore.util.Config;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.format.TextColor;
import java.io.File;
import java.io.IOException;
import java.util.*;

public final class ArmyManager implements Listener, CommandExecutor {
    private static final List<String> ARMIES = List.of("over", "nether", "end");
    private final JavaPlugin plugin;
    private final YamlConfiguration cfg;
    private final File dataFile;
    private final YamlConfiguration data;
    private final Map<UUID,String> armies = new HashMap<>();
    private final Map<String,String> leaders = new HashMap<>();
    private final Map<UUID,Long> playedMillis = new HashMap<>();
    private final Map<UUID,Long> sessionStarted = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();
    private final String menuTitle;
    private final long requiredMillis;

    public ArmyManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.cfg = Config.load(plugin);
        this.dataFile = new File(plugin.getDataFolder(), "army-data.yml");
        this.data = YamlConfiguration.loadConfiguration(dataFile);
        this.menuTitle = Config.color(cfg.getString("army.gui.title", "&4&lARMY SELECTION"));
        this.requiredMillis = Math.max(0, cfg.getLong("army.selection-delay-after-join-seconds", 120)) * 1000L;
        for (String key : data.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                String selected = data.getString(key + ".army");
                if (selected != null && ARMIES.contains(selected)) armies.put(id, selected);
                playedMillis.put(id, Math.max(0, data.getLong(key + ".playtime-ms", 0)));
            } catch (IllegalArgumentException ignored) {}
        }
        for (String a : ARMIES) {
            String name = cfg.getString("army.leader-names." + a, "");
            if (name != null && !name.isBlank()) leaders.put(a, name);
        }
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            for (Player p : Bukkit.getOnlinePlayers()) {
                UUID id = p.getUniqueId();
                if (sessionStarted.containsKey(id) && !Config.isDisabledWorld(cfg, p.getWorld())) {
                    long total = Math.max(0, now - sessionStarted.get(id));
                    if (!armies.containsKey(id)) {
                        p.sendActionBar(Config.color(cfg.getString("army.first-join-actionbar",
                                "&eJoin an Army using &f/army")));
                        if (total >= requiredMillis && pending.add(id)) open(p);
                        else if (total >= requiredMillis && pending.contains(id) &&
                                !p.getOpenInventory().getTitle().equals(menuTitle)) open(p);
                    }
                }
            }
        }, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::saveAll, 600L, 600L);
    }

    public String army(Player p) { return armies.get(p.getUniqueId()); }
    public String leaderArmy(String name) {
        for (var e : leaders.entrySet()) if (e.getValue().equalsIgnoreCase(name)) return e.getKey();
        return null;
    }
    public boolean isLeader(Player p) {
        String a = army(p);
        return a != null && p.getName().equalsIgnoreCase(leaders.getOrDefault(a, ""));
    }
    public String prefix(Player p) {
        String a = army(p);
        if (a == null) return "";
        return Config.color(cfg.getString("army.tab." + (isLeader(p) ? "leaders." : "members.") + a, ""));
    }
    public boolean hasSelected(UUID id) { return armies.containsKey(id); }
    public void shutdown() { for (UUID id : new ArrayList<>(sessionStarted.keySet())) { addSessionTime(id); data.set(id + ".playtime-ms", playedMillis.getOrDefault(id, 0L)); data.set(id + ".army", armies.get(id)); } saveAll(); }

    @EventHandler public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if (!Config.isDisabledWorld(cfg, p.getWorld())) sessionStarted.put(id, System.currentTimeMillis());
        if (!armies.containsKey(id)) {
            pending.add(id);
            p.sendActionBar(Config.color(cfg.getString("army.first-join-actionbar", "&eJoin an Army using &f/army")));
            // Army selection opens automatically after the configured online join delay.
        }
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        addSessionTime(id);
        pending.remove(id);
        savePlayer(id);
    }
    private void addSessionTime(UUID id) {
        Long start = sessionStarted.remove(id);
        if (start != null) playedMillis.merge(id, Math.max(0, System.currentTimeMillis() - start), Long::sum);
    }
    private void savePlayer(UUID id) {
        data.set(id + ".playtime-ms", playedMillis.getOrDefault(id, 0L));
        data.set(id + ".army", armies.get(id));
        saveAll();
    }
    private void saveAll() {
        for (UUID id : sessionStarted.keySet()) {
            long start = sessionStarted.get(id);
            data.set(id + ".playtime-ms", playedMillis.getOrDefault(id, 0L) +
                    Math.max(0, System.currentTimeMillis() - start));
            data.set(id + ".army", armies.get(id));
        }
        try { data.save(dataFile); } catch (IOException ex) {
            plugin.getLogger().warning("Could not save army-data.yml: " + ex.getMessage());
        }
    }

    public boolean handleAdminCommand(CommandSender sender, String[] args) {
        if (args.length == 2 && ARMIES.contains(args[0].toLowerCase(Locale.ROOT))
                && args[1].equalsIgnoreCase("set")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("§cThis command can only be used in-game.");
                return true;
            }
            if (!p.hasPermission("unstablecore.admin")) {
                p.sendMessage("§cNo permission.");
                return true;
            }
            String army = args[0].toLowerCase(Locale.ROOT);
            World.Environment expected = switch (army) {
                case "over" -> World.Environment.NORMAL;
                case "nether" -> World.Environment.NETHER;
                case "end" -> World.Environment.THE_END;
                default -> null;
            };
            if (p.getWorld().getEnvironment() != expected) {
                p.sendMessage(Config.color("&cStand in the " + army.toUpperCase(Locale.ROOT) + " dimension to set its army spawn."));
                return true;
            }
            Location loc = p.getLocation();
            String path = "army.teleport." + army + ".";
            cfg.set(path + "world", p.getWorld().getName());
            cfg.set(path + "x", loc.getX());
            cfg.set(path + "y", loc.getY());
            cfg.set(path + "z", loc.getZ());
            cfg.set(path + "yaw", loc.getYaw());
            cfg.set(path + "pitch", loc.getPitch());
            try {
                cfg.save(new File(plugin.getDataFolder(), "confin.yml"));
                p.sendMessage(Config.color("&a" + army.toUpperCase(Locale.ROOT) + " army spawn saved at your current location."));
            } catch (IOException ex) {
                p.sendMessage(Config.color("&cCould not save army spawn: " + ex.getMessage()));
            }
            return true;
        }
        return false;
    }

    private Location armySpawn(String army) {
        String path = "army.teleport." + army + ".";
        String worldName = cfg.getString(path + "world");
        if (worldName == null || worldName.isBlank()) return null;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        return new Location(world, cfg.getDouble(path + "x"), cfg.getDouble(path + "y"),
                cfg.getDouble(path + "z"), (float) cfg.getDouble(path + "yaw"),
                (float) cfg.getDouble(path + "pitch"));
    }


    private Location armyWarp(String army) {
        String path = "army.warps." + army + ".";
        String worldName = cfg.getString(path + "world");
        if (worldName == null || worldName.isBlank()) return null;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        return new Location(world, cfg.getDouble(path + "x"), cfg.getDouble(path + "y"),
                cfg.getDouble(path + "z"), (float) cfg.getDouble(path + "yaw"),
                (float) cfg.getDouble(path + "pitch"));
    }

    private String normalizeArmy(String value) {
        String a = value.toLowerCase(Locale.ROOT);
        if (a.equals("overworld")) a = "over";
        return ARMIES.contains(a) ? a : null;
    }

    private boolean handleWarpCommand(CommandSender sender, String[] args) {
        if (args.length < 2 || !args[0].equalsIgnoreCase("warp")) return false;
        if (!(sender instanceof Player p)) {
            sender.sendMessage("§cThis command can only be used in-game.");
            return true;
        }
        if (args[1].equalsIgnoreCase("set")) {
            String ownArmy = army(p);
            boolean admin = p.hasPermission("unstablecore.admin");
            String targetArmy = args.length >= 3 ? normalizeArmy(args[2]) : ownArmy;
            if (targetArmy == null || args.length > 3) {
                p.sendMessage("§cUsage: /army warp set [over|nether|end]");
                return true;
            }
            if (!admin && (ownArmy == null || !ownArmy.equals(targetArmy) || !isLeader(p))) {
                p.sendMessage("§cOnly your army leader or an admin can set this army warp.");
                return true;
            }
            Location loc = p.getLocation();
            String path = "army.warps." + targetArmy + ".";
            cfg.set(path + "world", p.getWorld().getName());
            cfg.set(path + "x", loc.getX());
            cfg.set(path + "y", loc.getY());
            cfg.set(path + "z", loc.getZ());
            cfg.set(path + "yaw", loc.getYaw());
            cfg.set(path + "pitch", loc.getPitch());
            try {
                cfg.save(new File(plugin.getDataFolder(), "confin.yml"));
                p.sendMessage(Config.color("&a" + targetArmy.toUpperCase(Locale.ROOT) + " army warp saved."));
            } catch (IOException ex) {
                p.sendMessage(Config.color("&cCould not save army warp: " + ex.getMessage()));
            }
            return true;
        }
        String targetArmy = normalizeArmy(args[1]);
        if (targetArmy == null || args.length != 2) {
            p.sendMessage("§cUsage: /army warp <over|nether|end>");
            return true;
        }
        String ownArmy = army(p);
        if (ownArmy == null || !ownArmy.equals(targetArmy)) {
            p.sendMessage("§cYou can only use your own army's warp.");
            return true;
        }
        Location destination = armyWarp(targetArmy);
        if (destination == null) {
            p.sendMessage("§cYour army warp has not been set yet.");
            return true;
        }
        p.teleportAsync(destination).thenAccept(success -> {
            if (success) p.sendMessage("§aTeleported to your army warp.");
            else p.sendMessage("§cTeleport failed.");
        });
        return true;
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (handleWarpCommand(sender, args)) return true;
        if (args.length == 0) {
            if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
            open(p); return true;
        }
        if (args.length == 4 && args[1].equalsIgnoreCase("leader") && args[2].equalsIgnoreCase("set")) {
            if (!sender.hasPermission("unstablecore.admin")) { sender.sendMessage("§cNo permission."); return true; }
            String a = args[0].equalsIgnoreCase("overworld") ? "over" : args[0].toLowerCase();
            if (!ARMIES.contains(a)) { sender.sendMessage("§cArmy must be over, nether or end."); return true; }
            leaders.put(a, args[3]);
            cfg.set("army.leader-names." + a, args[3]);
            try { cfg.save(new File(plugin.getDataFolder(), "confin.yml")); }
            catch (IOException ex) { sender.sendMessage("§cCould not save leader."); return true; }
            sender.sendMessage("§a" + args[3] + " is now " + a + " leader.");
            return true;
        }
        sender.sendMessage("§e/army | /army warp <over|nether|end> | /army warp set [over|nether|end] | /army over|nether|end leader set <player>");
        return true;
    }

    private List<String> allowedArmies(Player p) {
        String world = p.getWorld().getName();
        List<String> configured = cfg.getStringList("army.worlds." + world + ".allowed-armies");
        if (configured.isEmpty()) return ARMIES;
        return configured.stream().map(s -> s.toLowerCase(Locale.ROOT))
                .filter(ARMIES::contains).toList();
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String selected = army(player);
        if (selected == null) return;
        boolean leader = isLeader(player);
        String path = "army.chat." + (leader ? "leaders." : "members.") + selected;
        String raw = cfg.getString(path, leader
                ? cfg.getString("army.chat.leaders." + selected, "")
                : cfg.getString("army.chat.members." + selected, ""));
        if (raw == null || raw.isBlank()) return;
        Component prefix = LegacyComponentSerializer.legacyAmpersand().deserialize(raw);
        String colorCode = cfg.getString("army.chat.message-colors." + selected, "&f");
        TextColor textColor = LegacyComponentSerializer.legacyAmpersand()
                .deserialize(colorCode).style().color();
        Component name = Component.text(player.getName()).color(textColor);
        event.renderer((source, sourceDisplayName, message, viewer) ->
                prefix.append(Component.space()).append(name)
                        .append(Component.text(": ").color(textColor))
                        .append(message.color(textColor)));
    }

    private void open(Player p) {
        if (armies.containsKey(p.getUniqueId())) { p.sendMessage(Config.color("&cYou have already joined the " + armies.get(p.getUniqueId()).toUpperCase(Locale.ROOT) + " army.")); return; }
        Inventory inv = Bukkit.createInventory(null, 27, menuTitle);
        List<String> allowed = allowedArmies(p);
        if (allowed.contains("over")) add(inv, 11, "OVERWORLD", Material.GRASS_BLOCK);
        if (allowed.contains("nether")) add(inv, 13, "NETHER", Material.NETHERRACK);
        if (allowed.contains("end")) add(inv, 15, "END", Material.END_STONE);
        p.openInventory(inv);
    }
    private void add(Inventory inv, int slot, String name, Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(Config.color("&e&l" + name));
        item.setItemMeta(meta);
        inv.setItem(slot, item);
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !e.getView().getTitle().equals(menuTitle)) return;
        if (Config.isDisabledWorld(cfg, p.getWorld())) { e.setCancelled(true); return; }
        e.setCancelled(true);
        ItemStack item = e.getCurrentItem();
        if (item == null) return;
        String selected = switch (item.getType()) {
            case GRASS_BLOCK -> "over";
            case NETHERRACK -> "nether";
            case END_STONE -> "end";
            default -> null;
        };
        if (selected == null) return;
        if (!allowedArmies(p).contains(selected)) {
            p.sendMessage(Config.color("&cThis army is not available in this world."));
            return;
        }
        if (armies.containsKey(p.getUniqueId())) { p.closeInventory(); p.sendMessage(Config.color("&cYou have already selected an army.")); return; }
        Location destination = armySpawn(selected);
        if (destination == null) {
            p.sendMessage(Config.color("&cThe " + selected.toUpperCase(Locale.ROOT) + " army spawn has not been set by an admin yet."));
            return;
        }
        UUID id = p.getUniqueId();
        armies.put(id, selected);
        pending.remove(id);
        savePlayer(id);
        p.closeInventory();
        p.sendMessage(Config.color("&aYou joined the " + selected.toUpperCase(Locale.ROOT) + " army!"));
        p.teleportAsync(destination);
    }
    @EventHandler public void close(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !e.getView().getTitle().equals(menuTitle)) return;
        if (Config.isDisabledWorld(cfg, p.getWorld())) return;
        UUID id = p.getUniqueId();
        if (!armies.containsKey(id) && (sessionStarted.containsKey(id) ? System.currentTimeMillis() - sessionStarted.get(id) : 0L) >= requiredMillis) {
            Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline() && !armies.containsKey(id)) open(p); });
        }
    }
}
