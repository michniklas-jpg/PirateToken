package de.piratetoken;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlayerStats {

    public record Found(long nr, String tier, String material, int enchants, long time) {}

    public UUID uuid;
    public String name = "?";
    public double luck = 0.0;
    public long total = 0;
    public long sinceReward = 0;
    public String day = "";
    public long todayCount = 0;
    public final long[] tiers = new long[Tier.values().length];
    public final Map<String, Long> ores = new HashMap<>();
    public final List<Found> recent = new ArrayList<>();

    public long totalRewards() {
        long sum = 0;
        for (long t : tiers) sum += t;
        return sum;
    }

    public long todayRewards() {
        return day.equals(LocalDate.now().toString()) ? todayCount : 0;
    }

    public void addFound(Found f) {
        String d = LocalDate.now().toString();
        if (!d.equals(day)) {
            day = d;
            todayCount = 0;
        }
        todayCount++;
        recent.add(0, f);
        while (recent.size() > 5) recent.remove(recent.size() - 1);
    }
}
