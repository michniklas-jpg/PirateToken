package de.piratetoken;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class StatsGui {

    public static final int CLOSE_SLOT = 49;

    public static final class Holder implements InventoryHolder {
        private Inventory inv;

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private static final LegacyComponentSerializer LEG = LegacyComponentSerializer.legacyAmpersand();
    private static final NumberFormat NF = NumberFormat.getIntegerInstance(Locale.GERMANY);

    private record OreInfo(String category, Material icon, String name, String color) {}

    private static final OreInfo[] ORES = {
            new OreInfo("COAL", Material.COAL_ORE, "Kohle", "&8"),
            new OreInfo("COPPER", Material.COPPER_ORE, "Kupfer", "&6"),
            new OreInfo("IRON", Material.IRON_ORE, "Eisen", "&f"),
            new OreInfo("GOLD", Material.GOLD_ORE, "Gold", "&e"),
            new OreInfo("REDSTONE", Material.REDSTONE_ORE, "Redstone", "&c"),
            new OreInfo("LAPIS", Material.LAPIS_ORE, "Lapislazuli", "&9"),
            new OreInfo("DIAMOND", Material.DIAMOND_ORE, "Diamant", "&b"),
            new OreInfo("EMERALD", Material.EMERALD_ORE, "Smaragd", "&a"),
            new OreInfo("NETHER_QUARTZ", Material.NETHER_QUARTZ_ORE, "Nether-Quarz", "&f"),
            new OreInfo("NETHER_GOLD", Material.NETHER_GOLD_ORE, "Nether-Gold", "&6"),
            new OreInfo("ANCIENT_DEBRIS", Material.ANCIENT_DEBRIS, "Antiker Schutt", "&5"),
    };

    private static final int[] ORE_SLOTS = {28, 29, 30, 31, 32, 33, 34, 38, 39, 41, 42};

    private static final Material[] BAR_COLORS = {
            Material.RED_STAINED_GLASS_PANE,
            Material.ORANGE_STAINED_GLASS_PANE,
            Material.ORANGE_STAINED_GLASS_PANE,
            Material.YELLOW_STAINED_GLASS_PANE,
            Material.YELLOW_STAINED_GLASS_PANE,
            Material.LIME_STAINED_GLASS_PANE,
            Material.GREEN_STAINED_GLASS_PANE
    };

    private static final long[] RANK_AT = {0, 100, 500, 2000, 5000, 10000};
    private static final String[] RANK_NAME = {
            "&7Landratte", "&aSchürfer", "&2Bergmann", "&bMinenmeister", "&dSchatzjäger", "&6&lPiratenkönig"
    };

    private StatsGui() {}

    // ---------- Hilfsmethoden ----------

    private static Component c(String s) {
        return LEG.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack item(Material m, String name, boolean glow, String... lore) {
        ItemStack stack = new ItemStack(m);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(c(name));
        if (lore.length > 0) {
            List<Component> l = new ArrayList<>();
            for (String s : lore) l.add(c(s));
            meta.lore(l);
        }
        for (ItemFlag f : ItemFlag.values()) meta.addItemFlags(f);
        if (glow) meta.setEnchantmentGlintOverride(true);
        stack.setItemMeta(meta);
        return stack;
    }

    private static ItemStack pane(Material m) {
        return item(m, " ", false);
    }

    private static String bar(double fraction, int len, String on, String off) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, fraction)) * len);
        return on + "█".repeat(filled) + off + "█".repeat(len - filled);
    }

    private static int rankIndex(long total) {
        int idx = 0;
        for (int i = 0; i < RANK_AT.length; i++) if (total >= RANK_AT[i]) idx = i;
        return idx;
    }

    // ---------- GUI ----------

    public static void open(PirateTokenPlugin plugin, Player player) {
        PlayerStats s = plugin.getStats(player);
        double chance = plugin.chanceFor(s.luck);
        double maxChance = plugin.getMaxChance();
        long rewards = s.totalRewards();

        Holder holder = new Holder();
        Inventory inv = Bukkit.createInventory(holder, 54, LEG.deserialize("&6&l☠ &e&lPiraten-Schatz &6&l☠"));
        holder.inv = inv;

        // Hintergrund + Rahmen
        for (int i = 0; i < 54; i++) {
            int row = i / 9, col = i % 9;
            boolean border = row == 0 || row == 5 || col == 0 || col == 8;
            boolean corner = (row == 0 || row == 5) && (col == 0 || col == 8);
            if (corner) inv.setItem(i, pane(Material.ORANGE_STAINED_GLASS_PANE));
            else if (border) inv.setItem(i, pane(Material.BLACK_STAINED_GLASS_PANE));
            else inv.setItem(i, pane(Material.GRAY_STAINED_GLASS_PANE));
        }

        // Spielerkopf mit Rang
        int rank = rankIndex(s.total);
        List<String> headLore = new ArrayList<>();
        headLore.add("&7Rang: " + RANK_NAME[rank]);
        headLore.add("&7Erze abgebaut: &f" + NF.format(s.total));
        if (rank < RANK_AT.length - 1) {
            long from = RANK_AT[rank], to = RANK_AT[rank + 1];
            double frac = (double) (s.total - from) / (to - from);
            headLore.add("");
            headLore.add("&7Nächster Rang: " + RANK_NAME[rank + 1]);
            headLore.add(bar(frac, 14, "&a", "&8") + " &7" + NF.format(s.total) + "/" + NF.format(to));
        } else {
            headLore.add("");
            headLore.add("&6Höchster Rang erreicht!");
        }
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) head.getItemMeta();
        sm.setOwningPlayer(player);
        sm.displayName(c("&6&l" + player.getName()));
        List<Component> hl = new ArrayList<>();
        for (String line : headLore) hl.add(c(line));
        sm.lore(hl);
        head.setItemMeta(sm);
        inv.setItem(4, head);

        // Glück
        String keep = plugin.getLuckAfterReward() <= 0
                ? "&8Nach einem Fund wird es zurückgesetzt."
                : "&8Nach einem Fund bleiben " + Math.round(plugin.getLuckAfterReward() * 100) + "% übrig.";
        inv.setItem(10, item(Material.NETHER_STAR, "&e&lDein Glück", true,
                "",
                "&7Glückspunkte: &f" + PirateTokenPlugin.f1(s.luck),
                "&7Schatz-Chance: &a" + PirateTokenPlugin.f1(chance) + "%",
                "&7Maximum: &c" + PirateTokenPlugin.f1(maxChance) + "%",
                "",
                "&8Jedes Erz erhöht dein Glück.",
                keep));

        // Erze insgesamt
        inv.setItem(12, item(Material.DIAMOND_PICKAXE, "&b&lErze abgebaut", false,
                "",
                "&7Insgesamt: &f" + NF.format(s.total),
                "&7Seit letztem Fund: &f" + NF.format(s.sinceReward)));

        // Schätze
        String avg = rewards > 0 ? NF.format(Math.round((double) s.total / rewards)) : "-";
        inv.setItem(14, item(Material.ENDER_CHEST, "&d&lGefundene Schätze", false,
                "",
                "&7Insgesamt: &f" + NF.format(rewards),
                "&7Ø Erze pro Schatz: &f" + avg));

        // Seit letztem Fund
        inv.setItem(16, item(Material.CLOCK, "&a&lSeit dem letzten Fund", false,
                "",
                "&7Erze ohne Fund: &f" + NF.format(s.sinceReward),
                "",
                "&8Keine Sorge, dein Glück steigt weiter!"));

        // Fortschrittsbalken (Chance im Verhältnis zum Maximum)
        double frac = maxChance > 0 ? chance / maxChance : 0;
        int filled = (int) Math.round(Math.max(0, Math.min(1, frac)) * 7);
        for (int i = 0; i < 7; i++) {
            Material m = i < filled ? BAR_COLORS[i] : Material.BLACK_STAINED_GLASS_PANE;
            inv.setItem(19 + i, item(m, "&6&lSchatz-Chance", false,
                    "",
                    bar(frac, 20, "&a", "&8"),
                    "&7Aktuell: &a" + PirateTokenPlugin.f1(chance) + "% &8/ &c" + PirateTokenPlugin.f1(maxChance) + "%"));
        }

        // Erze einzeln
        for (int i = 0; i < ORES.length; i++) {
            OreInfo o = ORES[i];
            long count = s.ores.getOrDefault(o.category(), 0L);
            double pct = s.total > 0 ? 100.0 * count / s.total : 0;
            ItemStack it = item(o.icon(), o.color() + "&l" + o.name(), false,
                    "",
                    "&7Abgebaut: &f" + NF.format(count),
                    "&7Anteil: &f" + PirateTokenPlugin.f1(pct) + "%",
                    bar(pct / 100.0, 12, o.color(), "&8"),
                    "",
                    "&7Glück pro Erz: &a+" + PirateTokenPlugin.f1(plugin.oreLuck(o.category())));
            it.setAmount((int) Math.max(1, Math.min(64, count)));
            inv.setItem(ORE_SLOTS[i], it);
        }

        // Schätze nach Seltenheit
        List<String> tierLore = new ArrayList<>();
        tierLore.add("");
        for (Tier t : Tier.values()) {
            tierLore.add(t.display + "&7: &f" + NF.format(s.tiers[t.ordinal()]));
        }
        inv.setItem(40, item(Material.ENCHANTED_BOOK, "&d&lSchätze nach Seltenheit", true,
                tierLore.toArray(new String[0])));

        // Rangliste
        List<String> top = new ArrayList<>();
        top.add("");
        List<PlayerStats> best = plugin.getTopPlayers(5);
        if (best.isEmpty()) top.add("&8Noch niemand hat Erze abgebaut.");
        for (int i = 0; i < best.size(); i++) {
            PlayerStats p = best.get(i);
            String col = p.name.equals(player.getName()) ? "&a" : "&f";
            top.add("&e" + (i + 1) + ". " + col + p.name + " &7- &6" + NF.format(p.total) + " Erze");
        }
        inv.setItem(47, item(Material.GOLD_INGOT, "&6&lTop Bergleute", false, top.toArray(new String[0])));

        // Schließen
        inv.setItem(CLOSE_SLOT, item(Material.BARRIER, "&c&lSchließen", false, "", "&7Klicke zum Schließen."));

        // Info
        inv.setItem(51, item(Material.BOOK, "&b&lSo funktioniert's", false,
                "",
                "&7Baue Erze ab und sammle &eGlück&7.",
                "&7Mit jedem Erz steigt deine Chance",
                "&7auf einen &dPiraten-Schatz&7:",
                "&7Bücher oder verzauberte Rüstung!",
                "",
                "&7Start-Chance: &f" + PirateTokenPlugin.f1(plugin.getBaseChance()) + "%",
                "&7Pro Glückspunkt: &a+" + PirateTokenPlugin.f1(plugin.getChancePerLuck()) + "%",
                "",
                "&8Mehr Glück = bessere Belohnung!"));

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.7f, 1.2f);
    }
}
