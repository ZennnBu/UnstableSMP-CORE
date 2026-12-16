package lol.peaksmp.unstablecore;

import lol.peaksmp.unstablecore.army.ArmyManager;
import lol.peaksmp.unstablecore.combat.CombatManager;
import lol.peaksmp.unstablecore.death.DeathManager;
import lol.peaksmp.unstablecore.death.ResourcePackManager;
import lol.peaksmp.unstablecore.mobs.CaveMobManager;
import lol.peaksmp.unstablecore.starterkit.StarterKitManager;
import lol.peaksmp.unstablecore.tab.TabManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class UnstableCore extends JavaPlugin {
    private ArmyManager armyManager;
    @Override public void onEnable() {
        saveResource("confin.yml", false);
        armyManager = new ArmyManager(this);
        DeathManager deathManager = new DeathManager(this);
        deathManager.register();
        new ResourcePackManager(this).register();
        new CombatManager(this).register();
        new StarterKitManager(this).register();
        new CaveMobManager(this).register();
        armyManager.start();
        new TabManager(this, armyManager).start();
        getServer().getPluginManager().registerEvents(armyManager, this);
        if (getCommand("army") != null) getCommand("army").setExecutor(armyManager);
        if (getCommand("uc") != null) getCommand("uc").setExecutor((sender, command, label, args) -> {
            if (armyManager.handleAdminCommand(sender, args)) return true;
            return deathManager.onCommand(sender, command, label, args);
        });
        getLogger().info("UnstableSMP-CORE enabled.");
    }
    @Override public void onDisable() {
        if (armyManager != null) armyManager.shutdown();
        getLogger().info("UnstableSMP-CORE disabled.");
    }
}
