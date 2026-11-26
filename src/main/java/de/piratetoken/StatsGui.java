package de.piratetoken;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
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

    public enum Page { MAIN, ORES, TOP }

    public static final class Holder implements InventoryHolder {
        private Inventory inv;
        private Page page;

        public Page getPage() {
            return page;
        }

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

    // ================= Hilfsmethoden =================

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

    private static ItemStack head(OfflinePlayer op, String name, String... lore) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) head.getItemMeta();
        sm.setOwningPlayer(op);
        sm.displayName(c(name));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(c(s));
        sm.lore(l);
        head.setItemMeta(sm);
        return head;
    }

    private static void fill(Inventory inv, Material m) {
        for (int i = 0; i < 54; i++) inv.setItem(i, pane(m));
    }

    private static String bar(double fraction, int len, String on, String off) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, fraction)) * len);
        return on + "█".repeat(filled) + off + "█".repeat(len - filled);
    }

    private static String pct(double fraction) {
        return PirateTokenPlugin.f1(fraction * 100.0) + "%";
    }

    private static int rankIndex(long total) {
        int idx = 0;
        for (int i = 0; i < RANK_AT.length; i++) if (total >= RANK_AT[i]) idx = i;
        return idx;
    }

    private static String germanItem(String mat) {
        if (mat.equals("ENCHANTED_BOOK")) return "Verzaubertes Buch";
        String[] parts = mat.split("_");
        if (parts.length == 2) {
            String prefix = switch (parts[0]) {
                case "LEATHER" -> "Leder";
                case "CHAINMAIL" -> "Ketten";
                case "IRON" -> "Eisen";
                case "GOLDEN" -> "Gold";
                case "DIAMOND" -> "Diamant";
                case "NETHERITE" -> "Netherit";
                default -> parts[0];
            };
            String piece = switch (parts[1]) {
                case "HELMET" -> "Helm";
                case "CHESTPLATE" -> "Brustplatte";
                case "LEGGINGS" -> "Hose";
                case "BOOTS" -> "Stiefel";
                default -> parts[1];
            };
            return prefix + "-" + piece;
        }
        return mat;
    }

    private static String ago(long epochSec) {
        long d = Math.max(0, System.currentTimeMillis() / 1000 - epochSec);
        if (d < 60) return "vor " + d + " Sek.";
        if (d < 3600) return "vor " + (d / 60) + " Min.";
        if (d < 86400) return "vor " + (d / 3600) + " Std.";
        return "vor " + (d / 86400) + " Tagen";
    }

    // ================= Oeffnen / Klicks =================

    public static void open(PirateTokenPlugin plugin, Player player, Page page, boolean sound) {
        Holder holder = new Holder();
        holder.page = page;
        String title = switch (page) {
            case MAIN -> "&6&l☠ &e&lPiratenrausch &6&l☠";
            case ORES -> "&b&l⛏ &3&lErz-Statistik";
            case TOP -> "&6&l★ &e&lTop Bergleute";
        };
        Inventory inv = Bukkit.createInventory(holder, 54, LEG.deserialize(title));
        holder.inv = inv;

        switch (page) {
            case MAIN -> buildMain(plugin, player, inv);
            case ORES -> buildOres(plugin, player, inv);
            case TOP -> buildTop(plugin, player, inv);
        }
        buildBottom(inv, page);

        player.openInventory(inv);
        if (sound) player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.7f, 1.2f);
    }

    public static void handleClick(PirateTokenPlugin plugin, Player p, Holder h, int slot) {
        if (slot >= 47 && slot <= 53) {
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1f);
            p.closeInventory();
            return;
        }
        Page target = null;
        if (slot == 45) target = h.page == Page.MAIN ? Page.ORES : Page.MAIN;
        else if (slot == 46) target = h.page == Page.TOP ? Page.ORES : Page.TOP;
        if (target != null) {
            final Page t = target;
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
            Bukkit.getScheduler().runTask(plugin, () -> open(plugin, p, t, false));
        }
    }

    // ================= Untere Leiste (alle Seiten) =================

    private static void buildBottom(Inventory inv, Page page) {
        if (page == Page.MAIN) {
            inv.setItem(45, item(Material.DIAMOND_ORE, "&b&lErz-Statistik", false, "", "&7Alle Erze im Detail.", "&eKlicke zum Öffnen"));
            inv.setItem(46, item(Material.GOLD_INGOT, "&6&lRangliste", false, "", "&7Die besten Bergleute.", "&eKlicke zum Öffnen"));
        } else {
            inv.setItem(45, item(Material.ARROW, "&e&l← Zurück", false, "", "&7Zur Übersicht."));
            if (page == Page.ORES) {
                inv.setItem(46, item(Material.GOLD_INGOT, "&6&lRangliste", false, "", "&eKlicke zum Öffnen"));
            } else {
                inv.setItem(46, item(Material.DIAMOND_ORE, "&b&lErz-Statistik", false, "", "&eKlicke zum Öffnen"));
            }
        }
        for (int i = 47; i <= 53; i++) {
            inv.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, "&7✕ Schließen", false));
        }
        inv.setItem(50, item(Material.BARRIER, "&c&l✕ Schließen", false, "", "&7Klicke zum Schließen."));
    }

    // ================= Hauptseite =================

    private static void buildMain(PirateTokenPlugin plugin, Player player, Inventory inv) {
        PlayerStats s = plugin.getStats(player);
        double chance = plugin.chanceFor(s.luck);
        double maxChance = plugin.getMaxChance();
        long rewards = s.totalRewards();
        int rank = rankIndex(s.total);
        double[] odds = plugin.tierOdds(s.luck);

        fill(inv, Material.BLACK_STAINED_GLASS_PANE);

        // ---- Kopfzeile (wie "Goldrausch") ----
        inv.setItem(0, item(Material.GOLD_NUGGET, "&6&lPiratenrausch", true,
                "&7Baue Erze ab und finde Schätze!",
                "",
                "&7Rang: " + RANK_NAME[rank],
                "",
                "&8Mit jedem Erz steigt dein Glück.",
                "&8Mehr Glück = bessere Belohnung!"));

        double frac = maxChance > 0 ? chance / maxChance : 0;
        int filled = (int) Math.round(Math.max(0, Math.min(1, frac)) * 7);
        for (int i = 0; i < 7; i++) {
            Material m = i < filled ? BAR_COLORS[i] : Material.GRAY_STAINED_GLASS_PANE;
            inv.setItem(1 + i, item(m, "&6&lSchatz-Chance", false,
                    "",
                    bar(frac, 20, "&a", "&8"),
                    "&7Aktuell: &a" + PirateTokenPlugin.f1(chance) + "% &8/ &c" + PirateTokenPlugin.f1(maxChance) + "%"));
        }
        inv.setItem(8, item(Material.CLOCK, "&e&lHeute", false,
                "", "&7Schätze heute: &6" + NF.format(s.todayRewards())));

        // ---- Hauptgewinn ----
        for (int i = 9; i <= 17; i++) inv.setItem(i, pane(Material.ORANGE_STAINED_GLASS_PANE));
        inv.setItem(11, item(Material.GLOWSTONE_DUST, "&e✦", false));
        inv.setItem(15, item(Material.GLOWSTONE_DUST, "&e✦", false));
        inv.setItem(12, pane(Material.YELLOW_STAINED_GLASS_PANE));
        inv.setItem(14, pane(Material.YELLOW_STAINED_GLASS_PANE));
        inv.setItem(13, item(Material.NETHERITE_CHESTPLATE, "&6&l★ HAUPTGEWINN ★ &e&lNetherit-Rüstung", true,
                "",
                "&7Ein Schlag ins richtige Erz und du",
                "&7findest ein verzaubertes &6Netherit-Teil&7!",
                "",
                "&6✦ Jedes Erz kann es sein!",
                "",
                "&7Chance bei einem Fund: &6" + pct(odds[Tier.NETHERITE.ordinal()]),
                "&7Bisher gefunden: &6" + NF.format(s.tiers[Tier.NETHERITE.ordinal()])));

        // ---- 4 Belohnungs-Karten ----
        Tier[] cards = {Tier.BOOK, Tier.LIGHT, Tier.IRON, Tier.DIAMOND};
        int[] cardSlots = {19, 21, 23, 25};
        for (int i = 0; i < cards.length; i++) {
            Tier t = cards[i];
            inv.setItem(cardSlots[i], item(t.icon, t.color + "&l" + t.name, false,
                    "&7" + t.desc,
                    "",
                    "&7Chance bei Fund: &f" + pct(odds[t.ordinal()]),
                    "&7Gefunden: " + t.color + NF.format(s.tiers[t.ordinal()])));
        }

        // ---- Zwei breite Banner ----
        inv.setItem(28, pane(Material.MAGENTA_STAINED_GLASS_PANE));
        inv.setItem(30, pane(Material.MAGENTA_STAINED_GLASS_PANE));
        String keep = plugin.getLuckAfterReward() <= 0
                ? "&8Nach einem Fund wird es zurückgesetzt."
                : "&8Nach einem Fund bleiben " + Math.round(plugin.getLuckAfterReward() * 100) + "% übrig.";
        inv.setItem(29, item(Material.NETHER_STAR, "&d&lDein Glück", true,
                "&7wächst mit jedem Erz",
                "",
                "&7Glückspunkte: &f" + PirateTokenPlugin.f1(s.luck),
                "&7Schatz-Chance: &a" + PirateTokenPlugin.f1(chance) + "%",
                "&7Maximum: &c" + PirateTokenPlugin.f1(maxChance) + "%",
                "",
                keep));

        inv.setItem(32, pane(Material.YELLOW_STAINED_GLASS_PANE));
        inv.setItem(34, pane(Material.YELLOW_STAINED_GLASS_PANE));
        List<String> pick = new ArrayList<>();
        pick.add("&7Insgesamt: &f" + NF.format(s.total));
        pick.add("&7Seit letztem Fund: &f" + NF.format(s.sinceReward));
        pick.add("");
        if (rank < RANK_AT.length - 1) {
            long from = RANK_AT[rank], to = RANK_AT[rank + 1];
            pick.add("&7Nächster Rang: " + RANK_NAME[rank + 1]);
            pick.add(bar((double) (s.total - from) / (to - from), 14, "&a", "&8")
                    + " &7" + NF.format(s.total) + "/" + NF.format(to));
        } else {
            pick.add("&6Höchster Rang erreicht!");
        }
        inv.setItem(33, item(Material.DIAMOND_PICKAXE, "&e&lErze abgebaut", false, pick.toArray(new String[0])));

        // ---- Statistik-Zeile ----
        inv.setItem(37, pane(Material.GRAY_STAINED_GLASS_PANE));
        inv.setItem(39, pane(Material.GRAY_STAINED_GLASS_PANE));
        inv.setItem(41, pane(Material.GRAY_STAINED_GLASS_PANE));
        inv.setItem(43, pane(Material.GRAY_STAINED_GLASS_PANE));

        String avg = rewards > 0 ? NF.format(Math.round((double) s.total / rewards)) : "-";
        inv.setItem(38, item(Material.CHEST, "&e&lBisher gefunden", false,
                "",
                "&7Schätze: &6&l" + NF.format(rewards),
                "&7Ø Erze pro Schatz: &f" + avg));

        List<String> recent = new ArrayList<>();
        recent.add("");
        if (s.recent.isEmpty()) {
            recent.add("&8Noch nichts gefunden.");
        } else {
            for (PlayerStats.Found f : s.recent) {
                String col = "&f";
                try {
                    col = Tier.valueOf(f.tier()).color;
                } catch (IllegalArgumentException ignored) {
                }
                recent.add("&e#" + f.nr() + " " + col + germanItem(f.material())
                        + " &8(" + f.enchants() + " Verz.) &7" + ago(f.time()));
            }
        }
        inv.setItem(40, item(Material.BOOK, "&b&lZuletzt gefunden", false, recent.toArray(new String[0])));

        inv.setItem(42, item(Material.SUNFLOWER, "&e&lHeute gefunden", false,
                "",
                "&7Schätze: &6&l" + NF.format(s.todayRewards())));
    }

    // ================= Erz-Statistik =================

    private static void buildOres(PirateTokenPlugin plugin, Player player, Inventory inv) {
        PlayerStats s = plugin.getStats(player);
        fill(inv, Material.BLACK_STAINED_GLASS_PANE);

        int rank = rankIndex(s.total);
        List<String> headLore = new ArrayList<>();
        headLore.add("&7Rang: " + RANK_NAME[rank]);
        headLore.add("&7Erze abgebaut: &f" + NF.format(s.total));
        inv.setItem(4, head(player, "&6&l" + player.getName(), headLore.toArray(new String[0])));

        inv.setItem(11, item(Material.DIAMOND_PICKAXE, "&b&lErze abgebaut", false,
                "", "&7Insgesamt: &f" + NF.format(s.total)));
        inv.setItem(13, item(Material.NETHER_STAR, "&e&lDein Glück", true,
                "", "&7Glückspunkte: &f" + PirateTokenPlugin.f1(s.luck),
                "&7Schatz-Chance: &a" + PirateTokenPlugin.f1(plugin.chanceFor(s.luck)) + "%"));
        inv.setItem(15, item(Material.CLOCK, "&a&lSeit dem letzten Fund", false,
                "", "&7Erze ohne Fund: &f" + NF.format(s.sinceReward)));

        for (int i = 18; i <= 26; i++) inv.setItem(i, pane(Material.ORANGE_STAINED_GLASS_PANE));

        for (int i = 0; i < ORES.length; i++) {
            OreInfo o = ORES[i];
            long count = s.ores.getOrDefault(o.category(), 0L);
            double share = s.total > 0 ? (double) count / s.total : 0;
            ItemStack it = item(o.icon(), o.color() + "&l" + o.name(), false,
                    "",
                    "&7Abgebaut: &f" + NF.format(count),
                    "&7Anteil: &f" + pct(share),
                    bar(share, 12, o.color(), "&8"),
                    "",
                    "&7Glück pro Erz: &a+" + PirateTokenPlugin.f1(plugin.oreLuck(o.category())));
            it.setAmount((int) Math.max(1, Math.min(64, count)));
            inv.setItem(ORE_SLOTS[i], it);
        }

        List<String> tierLore = new ArrayList<>();
        tierLore.add("");
        for (Tier t : Tier.values()) tierLore.add(t.display() + "&7: &f" + NF.format(s.tiers[t.ordinal()]));
        inv.setItem(40, item(Material.ENCHANTED_BOOK, "&d&lSchätze nach Seltenheit", true, tierLore.toArray(new String[0])));
    }

    // ================= Rangliste =================

    private static void buildTop(PirateTokenPlugin plugin, Player player, Inventory inv) {
        fill(inv, Material.BLACK_STAINED_GLASS_PANE);

        inv.setItem(4, item(Material.GOLD_INGOT, "&6&lTop Bergleute", true,
                "", "&7Wer hat die meisten Erze abgebaut?"));
        for (int i = 9; i <= 17; i++) inv.setItem(i, pane(Material.ORANGE_STAINED_GLASS_PANE));

        List<PlayerStats> ranking = plugin.getRanking();
        int[] slots = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24};
        String[] cols = {"&6", "&f", "&c", "&e", "&e", "&7", "&7", "&7", "&7", "&7"};
        for (int i = 0; i < slots.length; i++) {
            if (i >= ranking.size()) {
                inv.setItem(slots[i], item(Material.GRAY_STAINED_GLASS_PANE, "&8#" + (i + 1) + " – frei", false));
                continue;
            }
            PlayerStats p = ranking.get(i);
            boolean me = p.uuid != null && p.uuid.equals(player.getUniqueId());
            OfflinePlayer op = p.uuid != null ? Bukkit.getOfflinePlayer(p.uuid) : player;
            inv.setItem(slots[i], head(op, cols[i] + "&l#" + (i + 1) + " " + (me ? "&a" : "&f") + p.name,
                    "",
                    "&7Erze: &6" + NF.format(p.total),
                    "&7Schätze: &d" + NF.format(p.totalRewards()),
                    "&7Rang: " + RANK_NAME[rankIndex(p.total)]));
        }

        int place = -1;
        for (int i = 0; i < ranking.size(); i++) {
            if (ranking.get(i).uuid != null && ranking.get(i).uuid.equals(player.getUniqueId())) {
                place = i + 1;
                break;
            }
        }
        PlayerStats me = plugin.getStats(player);
        inv.setItem(40, head(player, "&a&lDein Platz",
                "",
                place > 0 ? "&7Platz &e#" + place + " &7von &f" + ranking.size() : "&8Noch nicht platziert.",
                "&7Erze: &6" + NF.format(me.total)));
    }
}
