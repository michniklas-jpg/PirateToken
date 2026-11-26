package de.piratetoken;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class PirateTokenPlugin extends JavaPlugin implements Listener {

    private record Reward(ItemStack item, Tier tier) {}

    private final Random random = new Random();
    private final Set<Location> placedOres = new HashSet<>();
    private final Map<Material, Double> oreValues = new HashMap<>();
    private final Map<UUID, PlayerStats> stats = new HashMap<>();
    private File dataFile;

    private double baseChance;
    private double chancePerLuck;
    private double maxChance;
    private double luckAfterReward;
    private double qualityBonusPerLuck;
    private boolean ignorePlaced;
    private boolean showActionbar;

    // ---------- Start / Stop ----------

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        getDataFolder().mkdirs();
        dataFile = new File(getDataFolder(), "data.yml");
        loadData();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::saveData, 6000L, 6000L);
        getLogger().info("PirateToken aktiviert!");
    }

    @Override
    public void onDisable() {
        saveData();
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

    // ---------- Daten speichern / laden ----------

    private void loadData() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection players = y.getConfigurationSection("players");
        if (players == null) return;
        for (String key : players.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                ConfigurationSection s = players.getConfigurationSection(key);
                if (s == null) continue;
                PlayerStats ps = new PlayerStats();
                ps.uuid = id;
                ps.name = s.getString("name", "?");
                ps.day = s.getString("day", "");
                ps.todayCount = s.getLong("today", 0);
                for (String line : s.getStringList("recent")) {
                    try {
                        String[] p = line.split(";");
                        ps.recent.add(new PlayerStats.Found(Long.parseLong(p[0]), p[1], p[2],
                                Integer.parseInt(p[3]), Long.parseLong(p[4])));
                    } catch (RuntimeException ignored) {
                    }
                }
                ps.luck = s.getDouble("luck", 0.0);
                ps.total = s.getLong("total", 0);
                ps.sinceReward = s.getLong("since-reward", 0);
                for (Tier t : Tier.values()) ps.tiers[t.ordinal()] = s.getLong("tiers." + t.name(), 0);
                ConfigurationSection o = s.getConfigurationSection("ores");
                if (o != null) for (String k : o.getKeys(false)) ps.ores.put(k, o.getLong(k));
                stats.put(id, ps);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void saveData() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerStats> e : stats.entrySet()) {
            String base = "players." + e.getKey() + ".";
            PlayerStats ps = e.getValue();
            y.set(base + "name", ps.name);
            y.set(base + "luck", ps.luck);
            y.set(base + "total", ps.total);
            y.set(base + "since-reward", ps.sinceReward);
            y.set(base + "day", ps.day);
            y.set(base + "today", ps.todayCount);
            List<String> recent = new ArrayList<>();
            for (PlayerStats.Found f : ps.recent) {
                recent.add(f.nr() + ";" + f.tier() + ";" + f.material() + ";" + f.enchants() + ";" + f.time());
            }
            y.set(base + "recent", recent);
            for (Tier t : Tier.values()) y.set(base + "tiers." + t.name(), ps.tiers[t.ordinal()]);
            for (Map.Entry<String, Long> o : ps.ores.entrySet()) y.set(base + "ores." + o.getKey(), o.getValue());
        }
        try {
            y.save(dataFile);
        } catch (IOException ex) {
            getLogger().warning("Konnte data.yml nicht speichern: " + ex.getMessage());
        }
    }

    // ---------- Oeffentliche Helfer (fuer das GUI) ----------

    public PlayerStats getStats(Player p) {
        PlayerStats ps = stats.computeIfAbsent(p.getUniqueId(), id -> new PlayerStats());
        ps.name = p.getName();
        ps.uuid = p.getUniqueId();
        return ps;
    }

    public List<PlayerStats> getRanking() {
        return stats.values().stream()
                .filter(s -> s.total > 0)
                .sorted((a, b) -> Long.compare(b.total, a.total))
                .toList();
    }

    public double[] tierOdds(double luck) {
        double bonus = Math.min(0.35, luck * qualityBonusPerLuck);
        double[] thresholds = {0.40, 0.65, 0.85, 1.10};
        double[] odds = new double[Tier.values().length];
        double prev = 0;
        for (int i = 0; i < thresholds.length; i++) {
            double cum = Math.max(0, Math.min(1, thresholds[i] - bonus));
            odds[i] = cum - prev;
            prev = cum;
        }
        odds[Tier.NETHERITE.ordinal()] = 1 - prev;
        return odds;
    }

    public double chanceFor(double luck) {
        return Math.min(maxChance, baseChance + luck * chancePerLuck);
    }

    public double oreLuck(String category) {
        for (Map.Entry<Material, Double> e : oreValues.entrySet()) {
            if (category(e.getKey()).equals(category)) return e.getValue();
        }
        return 1.0;
    }

    public double getMaxChance() { return maxChance; }
    public double getBaseChance() { return baseChance; }
    public double getChancePerLuck() { return chancePerLuck; }
    public double getLuckAfterReward() { return luckAfterReward; }

    public static String f1(double v) {
        return String.format(Locale.GERMANY, "%.1f", v);
    }

    public static String category(Material m) {
        String n = m.name();
        if (n.startsWith("DEEPSLATE_")) n = n.substring("DEEPSLATE_".length());
        if (n.endsWith("_ORE")) n = n.substring(0, n.length() - "_ORE".length());
        return n;
    }

    private boolean isOre(Material m) {
        return oreValues.containsKey(m) || m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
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

        PlayerStats s = getStats(player);
        s.luck += oreValues.getOrDefault(type, 1.0);
        s.total++;
        s.sinceReward++;
        s.ores.merge(category(type), 1L, Long::sum);

        double chance = chanceFor(s.luck);

        if (random.nextDouble() * 100.0 < chance) {
            Reward reward = createReward(s.luck);
            Location loc = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
            e.getBlock().getWorld().dropItemNaturally(loc, reward.item());
            e.getBlock().getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, loc, 40, 0.4, 0.4, 0.4, 0.3);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            player.sendMessage(Component.text("☠ Piraten-Schatz! ", NamedTextColor.GOLD)
                    .append(Component.text("Du hast gefunden: ", NamedTextColor.YELLOW))
                    .append(reward.item().displayName()));
            s.tiers[reward.tier().ordinal()]++;
            int enchCount = reward.item().getType() == Material.ENCHANTED_BOOK
                    ? 1 : reward.item().getEnchantments().size();
            s.addFound(new PlayerStats.Found(s.totalRewards(), reward.tier().name(),
                    reward.item().getType().name(), enchCount, System.currentTimeMillis() / 1000));
            s.sinceReward = 0;
            s.luck = s.luck * luckAfterReward;
        } else if (showActionbar) {
            player.sendActionBar(Component.text("⛏ Glück: " + f1(s.luck)
                    + "  |  Schatz-Chance: " + f1(chance) + "%", NamedTextColor.GOLD));
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() instanceof StatsGui.Holder holder) {
            e.setCancelled(true);
            if (e.getClickedInventory() == e.getInventory() && e.getWhoClicked() instanceof Player p) {
                StatsGui.handleClick(this, p, holder, e.getRawSlot());
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof StatsGui.Holder) e.setCancelled(true);
    }

    // ---------- Belohnungen ----------

    private Reward createReward(double luck) {
        double quality = random.nextDouble() + Math.min(0.35, luck * qualityBonusPerLuck);

        if (quality < 0.40) {
            return new Reward(enchantedBook(quality), Tier.BOOK);
        } else if (quality < 0.65) {
            return new Reward(enchantedArmor(random.nextBoolean() ? "CHAINMAIL" : "IRON", 1 + random.nextInt(2)), Tier.LIGHT);
        } else if (quality < 0.85) {
            return new Reward(enchantedArmor("IRON", 2 + random.nextInt(2)), Tier.IRON);
        } else if (quality < 1.10) {
            return new Reward(enchantedArmor("DIAMOND", 2 + random.nextInt(3)), Tier.DIAMOND);
        } else {
            return new Reward(enchantedArmor("NETHERITE", 3 + random.nextInt(3)), Tier.NETHERITE);
        }
    }

    private List<Enchantment> allEnchantments() {
        List<Enchantment> list = new ArrayList<>();
        for (Enchantment ench : Registry.ENCHANTMENT) {
            if (!ench.getKey().getKey().contains("curse")) list.add(ench);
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

    // ---------- Befehle ----------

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
            PlayerStats ps = getStats(target);
            ps.luck = 0.0;
            ps.sinceReward = 0;
            sender.sendMessage(Component.text("Glück von " + target.getName() + " zurückgesetzt.", NamedTextColor.GREEN));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Nur Spieler können das nutzen.");
            return true;
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("info")) {
            PlayerStats s = getStats(player);
            player.sendMessage(Component.text("☠ Dein Glück: " + f1(s.luck)
                    + "  |  Schatz-Chance beim nächsten Erz: " + f1(chanceFor(s.luck)) + "%", NamedTextColor.GOLD));
            return true;
        }

        StatsGui.open(this, player, StatsGui.Page.MAIN, true);
        return true;
    }
}
