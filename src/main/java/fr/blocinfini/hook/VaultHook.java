package fr.blocinfini.hook;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Économie via Vault (XConomy s'y enregistre). */
public final class VaultHook {
    private static Economy eco;

    private VaultHook() {}

    public static void init() {
        eco = null;
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) return;
        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp != null) eco = rsp.getProvider();
    }

    public static boolean ready() { return eco != null; }

    /** Nom de l'économie (ex : XConomy), pour les rapports. */
    public static String name() {
        if (eco == null) return "aucune";
        try { return eco.getName(); } catch (Throwable t) { return "Vault"; }
    }

    public static double balance(OfflinePlayer p) { return eco == null ? 0 : eco.getBalance(p); }

    public static boolean has(OfflinePlayer p, double amount) { return eco != null && eco.has(p, amount); }

    public static boolean withdraw(OfflinePlayer p, double amount) {
        if (amount <= 0) return true;
        return eco != null && eco.withdrawPlayer(p, amount).transactionSuccess();
    }

    public static void deposit(OfflinePlayer p, double amount) {
        if (eco != null && amount > 0) eco.depositPlayer(p, amount);
    }
}
