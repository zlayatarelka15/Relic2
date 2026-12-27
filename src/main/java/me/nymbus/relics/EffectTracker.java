package me.nymbus.relics;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Выдаёт эффекты реликвий и снимает только их, не трогая зелья и маяки. */
final class EffectTracker {

    private static final int DURATION = 120;

    /** previous - эффект игрока, который был до нашего, чтобы вернуть его. */
    private record Applied(PotionEffect previous, int tick) {
    }

    private final Map<UUID, Map<PotionEffectType, Applied>> applied = new HashMap<>();

    void apply(Player p, Map<PotionEffectType, Integer> wanted) {
        Map<PotionEffectType, Applied> mine = applied.computeIfAbsent(p.getUniqueId(), id -> new HashMap<>());

        var iterator = mine.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            PotionEffectType type = entry.getKey();
            PotionEffect now = p.getPotionEffect(type);
            Integer level = wanted.get(type);
            boolean ours = ours(now);
            if (level != null && (!ours || now.getAmplifier() == level)) continue;
            if (ours) {
                p.removePotionEffect(type);
                restore(p, entry.getValue());
            }
            iterator.remove();
        }

        wanted.forEach((type, level) -> {
            PotionEffect now = p.getPotionEffect(type);
            boolean refresh = ours(now) && now.getAmplifier() == level && now.getDuration() <= 20;
            if (now != null && !refresh && now.getAmplifier() >= level) return;   // сильнее уже есть
            if (!mine.containsKey(type)) {
                mine.put(type, new Applied(ours(now) ? null : now, Bukkit.getCurrentTick()));
            }
            p.addPotionEffect(new PotionEffect(type, DURATION, level, true, false, true));
        });
    }

    private boolean ours(PotionEffect e) {
        return e != null && e.isAmbient() && !e.hasParticles()
                && !e.isInfinite() && e.getDuration() <= DURATION;
    }

    private void restore(Player p, Applied record) {
        PotionEffect old = record.previous();
        if (old == null) return;
        int left = old.isInfinite() ? PotionEffect.INFINITE_DURATION
                : old.getDuration() - (Bukkit.getCurrentTick() - record.tick());
        if (left > 0 || old.isInfinite()) p.addPotionEffect(old.withDuration(left));
    }

    /** После смерти, тотема или выхода старые записи не нужны. */
    void forget(Player p) {
        applied.remove(p.getUniqueId());
    }
}
