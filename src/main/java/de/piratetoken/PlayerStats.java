package de.piratetoken;

import java.util.HashMap;
import java.util.Map;

public final class PlayerStats {
    public String name = "?";
    public double luck = 0.0;
    public long total = 0;
    public long sinceReward = 0;
    public final long[] tiers = new long[Tier.values().length];
    public final Map<String, Long> ores = new HashMap<>();

    public long totalRewards() {
        long sum = 0;
        for (long t : tiers) sum += t;
        return sum;
    }
}
