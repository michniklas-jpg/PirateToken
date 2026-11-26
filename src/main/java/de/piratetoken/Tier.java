package de.piratetoken;

import org.bukkit.Material;

public enum Tier {
    BOOK("&dVerzauberte Bücher", Material.ENCHANTED_BOOK),
    LIGHT("&7Kette &f& &7Eisen (leicht)", Material.CHAINMAIL_CHESTPLATE),
    IRON("&fEisenrüstung", Material.IRON_CHESTPLATE),
    DIAMOND("&bDiamantrüstung", Material.DIAMOND_CHESTPLATE),
    NETHERITE("&8Netheritrüstung", Material.NETHERITE_CHESTPLATE);

    public final String display;
    public final Material icon;

    Tier(String display, Material icon) {
        this.display = display;
        this.icon = icon;
    }
}
