package de.piratetoken;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class PirateTokenPlugin extends JavaPlugin implements Listener {

    private NamespacedKey luckKey;
    private final Random random = new Random();
    private final Set<Location> placedOres = new HashSet<>();
    private final Map<Material, Double> oreValues = new HashMap<>();

    private double baseChance;
    private double chancePerLuck;
    private double maxChance;
    private double luckAfterReward;
    private double qualityBonusPerLuck;
    private boolean ignorePlaced;
    private boolean showActionbar;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        luckKey = new NamespacedKey(this, "luck");
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("PirateToken aktiviert!");
    }

    private void loadSettings() {
        reloadConfig();
        baseChance = getConfig().getDouble("base-chance", 1.0);
        chancePerLuck = getConfig().getDouble("chance-per-luck", 0.4);
        maxChance = getConfig().getDouble("max-chance", 35.0);
        luckAfterReward = getConfig().getDouble("luck-after-reward-multiplier", 0.0);
        qualityBonusPerLuck = getConfig().getDouble("quality-bonus-per-luck", 0.01);
        ignorePlaced = getConfig().getBoolean("ignore-player-placed-ores", true);
        showActionbar = getConfig().getBoolean("show-actionbar", true);

        oreValues.clear();
        ConfigurationSection section = getConfig().getConfigurationSection("ore-luck");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                Material m = Material.matchMaterial(key);
                if (m != null) oreValues.put(m, section.getDouble(key, 1.0));
            }
        }
    }

    private boolean isOre(Material m) {
        return oreValues.containsKey(m) || m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
    }

    // ---------- Glueck speichern (bleibt auch nach Neustart) ----------

    private double getLuck(Player p) {
        return p.getPersistentDataContainer().getOrDefault(luckKey, PersistentDataType.DOUBLE, 0.0);
    }

    private void setLuck(Player p, double value) {
        p.getPersistentDataContainer().set(luckKey, PersistentDataType.DOUBLE, value);
    }

    private double chanceFor(double luck) {
        return Math.min(maxChance, baseChance + luck * chancePerLuck);
    }

    // ---------- Events ----------

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (ignorePlaced && isOre(e.getBlock().getType())) {
            if (placedOres.size() > 50000) placedOres.clear();
            placedOres.add(e.getBlock().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player player = e.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL) return;

        Material type = e.getBlock().getType();
        if (!isOre(type)) return;

        if (ignorePlaced && placedOres.remove(e.getBlock().getLocation())) return;

        double luckBefore = getLuck(player);
        double luck = luckBefore + oreValues.getOrDefault(type, 1.0);
        double chance = chanceFor(luck);

        if (random.nextDouble() * 100.0 < chance) {
            ItemStack reward = createReward(luck);
            Location loc = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
            e.getBlock().getWorld().dropItemNaturally(loc, reward);
            e.getBlock().getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, loc, 40, 0.4, 0.4, 0.4, 0.3);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            player.sendMessage(Component.text("☠ Piraten-Schatz! ", NamedTextColor.GOLD)
                    .append(Component.text("Du hast gefunden: ", NamedTextColor.YELLOW))
                    .append(reward.displayName()));
            setLuck(player, luck * luckAfterReward);
        } else {
            setLuck(player, luck);
            if (showActionbar) {
                player.sendActionBar(Component.text(String.format(Locale.US,
                        "⛏ Glück: %.1f  |  Schatz-Chance: %.1f%%", luck, chance), NamedTextColor.GOLD));
            }
        }
    }

    // ---------- Belohnungen ----------

    private ItemStack createReward(double luck) {
        // Je mehr Glueck, desto hoeher die Qualitaet (0.0 bis max. ~1.35)
        double quality = random.nextDouble() + Math.min(0.35, luck * qualityBonusPerLuck);

        if (quality < 0.40) {
            return enchantedBook(quality);
        } else if (quality < 0.65) {
            return enchantedArmor(random.nextBoolean() ? "CHAINMAIL" : "IRON", 1 + random.nextInt(2));
        } else if (quality < 0.85) {
            return enchantedArmor("IRON", 2 + random.nextInt(2));
        } else if (quality < 1.10) {
            return enchantedArmor("DIAMOND", 2 + random.nextInt(3));
        } else {
            return enchantedArmor("NETHERITE", 3 + random.nextInt(3));
        }
    }

    private List<Enchantment> allEnchantments() {
        List<Enchantment> list = new ArrayList<>();
        for (Enchantment ench : Registry.ENCHANTMENT) {
            if (!ench.isCursed()) list.add(ench);
        }
        return list;
    }

    private ItemStack enchantedBook(double quality) {
        List<Enchantment> all = allEnchantments();
        Enchantment ench = all.get(random.nextInt(all.size()));
        int max = ench.getMaxLevel();
        int level = quality > 0.30 ? max : 1 + random.nextInt(max);

        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
        meta.addStoredEnchant(ench, level, true);
        book.setItemMeta(meta);
        return book;
    }

    private ItemStack enchantedArmor(String prefix, int enchantCount) {
        String[] pieces = {"HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS"};
        Material mat = Material.valueOf(prefix + "_" + pieces[random.nextInt(pieces.length)]);
        ItemStack item = new ItemStack(mat);

        List<Enchantment> candidates = new ArrayList<>();
        for (Enchantment ench : allEnchantments()) {
            if (ench.canEnchantItem(item)) candidates.add(ench);
        }
        Collections.shuffle(candidates, random);

        int added = 0;
        for (Enchantment ench : candidates) {
            if (added >= enchantCount) break;
            boolean conflict = false;
            for (Enchantment existing : item.getEnchantments().keySet()) {
                if (ench.conflictsWith(existing)) { conflict = true; break; }
            }
            if (conflict) continue;
            int level = 1 + random.nextInt(ench.getMaxLevel());
            item.addUnsafeEnchantment(ench, level);
            added++;
        }
        return item;
    }

    // ---------- Befehl ----------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("piratetoken.admin")) {
                sender.sendMessage(Component.text("Keine Berechtigung.", NamedTextColor.RED));
                return true;
            }
            loadSettings();
            sender.sendMessage(Component.text("Config neu geladen.", NamedTextColor.GREEN));
            return true;
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("reset")) {
            if (!sender.hasPermission("piratetoken.admin")) {
                sender.sendMessage(Component.text("Keine Berechtigung.", NamedTextColor.RED));
                return true;
            }
            Player target = getServer().getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(Component.text("Spieler nicht online.", NamedTextColor.RED));
                return true;
            }
            setLuck(target, 0.0);
            sender.sendMessage(Component.text("Glück von " + target.getName() + " zurückgesetzt.", NamedTextColor.GREEN));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Nur Spieler können das nutzen.");
            return true;
        }
        double luck = getLuck(player);
        player.sendMessage(Component.text(String.format(Locale.US,
                "☠ Dein Glück: %.1f  |  Schatz-Chance beim nächsten Erz: %.1f%%",
                luck, chanceFor(luck)), NamedTextColor.GOLD));
        return true;
    }
}
