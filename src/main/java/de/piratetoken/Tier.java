package de.piratetoken;

import org.bukkit.Material;

public enum Tier {
    BOOK("Verzaubertes Buch", "&d", Material.ENCHANTED_BOOK, "Zufälliges Enchanted Book"),
    LIGHT("Kette & Eisen", "&a", Material.CHAINMAIL_CHESTPLATE, "Leichte Rüstung, 1-2 Verz."),
    IRON("Eisen", "&f", Material.IRON_CHESTPLATE, "Eisenteil, 2-3 Verz."),
    DIAMOND("Diamant", "&b", Material.DIAMOND_CHESTPLATE, "Diamantteil, 2-4 Verz."),
    NETHERITE("Netherit", "&6", Material.NETHERITE_CHESTPLATE, "Netherit-Teil, 3-5 Verz.");

    public final String name;
    public final String color;
    public final Material icon;
    public final String desc;

    Tier(String name, String color, Material icon, String desc) {
        this.name = name;
        this.color = color;
        this.icon = icon;
        this.desc = desc;
    }

    public String display() {
        return color + name;
    }
}
