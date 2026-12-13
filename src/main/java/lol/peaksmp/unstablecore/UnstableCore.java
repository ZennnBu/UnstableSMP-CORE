package lol.peaksmp.unstablecore;

import lol.peaksmp.unstablecore.army.ArmyManager;
import lol.peaksmp.unstablecore.combat.CombatManager;
import lol.peaksmp.unstablecore.death.DeathManager;
import lol.peaksmp.unstablecore.mobs.CaveMobManager;
import lol.peaksmp.unstablecore.starterkit.StarterKitManager;
import lol.peaksmp.unstablecore.tab.TabManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class UnstableCore extends JavaPlugin {
    private ArmyManager armyManager;
    @Override public void onEnable() {
        saveResource("confin.yml", false);
        getConfig().options().copyDefaults(true);
        armyManager = new ArmyManager(this);
        new DeathManager(this).register();
        new CombatManager(this).register();
        new StarterKitManager(this).register();
        new CaveMobManager(this).register();
        new TabManager(this, armyManager).start();
        getServer().getPluginManager().registerEvents(armyManager, this);
        if (getCommand("army") != null) getCommand("army").setExecutor(armyManager);
        if (getCommand("uc") != null) getCommand("uc").setExecutor(new DeathManager(this));
        getLogger().info("UnstableSMP-CORE enabled.");
    }
    @Override public void onDisable() { getLogger().info("UnstableSMP-CORE disabled."); }
}
