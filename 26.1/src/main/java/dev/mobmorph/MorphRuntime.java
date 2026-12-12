package dev.mobmorph;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerBossEvent;
import org.jspecify.annotations.Nullable;

/** Transient per-player state (cooldowns, counters, timers). Not saved; rebuilt on morph. */
public final class MorphRuntime {
	/** Right-click timestamps per target entity, for the 5-clicks-in-5-seconds trigger. */
	public UUID clickTarget;
	public final LongArrayList clickTimes = new LongArrayList();
	/** Sneak-press timestamps for the 10-taps-in-12-seconds unmorph. */
	public final LongArrayList sneakTimes = new LongArrayList();
	public boolean lastSneakInput;

	private final Map<String, Long> cooldowns = new HashMap<>();
	/** Free-form integer state for abilities (timers, charge counters...). Cleared on morph change. */
	public final Map<String, Integer> ints = new HashMap<>();

	public @Nullable ServerBossEvent bossBar;

	/** Actions to run at a later server tick (charge-ups, fuses, delayed hits). Dropped when the morph changes. */
	public final java.util.List<Scheduled> scheduled = new java.util.ArrayList<>();

	public record Scheduled(long at, Runnable action) {}

	public void schedule(long now, int delay, Runnable action) {
		scheduled.add(new Scheduled(now + delay, action));
	}

	public void runScheduled(long now) {
		if (scheduled.isEmpty()) return;
		java.util.List<Scheduled> due = new java.util.ArrayList<>();
		scheduled.removeIf(s -> {
			if (s.at() <= now) { due.add(s); return true; }
			return false;
		});
		for (Scheduled s : due) s.action().run();
	}

	public boolean ready(String key, long now) {
		Long until = cooldowns.get(key);
		return until == null || now >= until;
	}

	public void cooldown(String key, long now, int ticks) {
		cooldowns.put(key, now + ticks);
	}

	public int getInt(String key) {
		return ints.getOrDefault(key, 0);
	}

	public void setInt(String key, int value) {
		ints.put(key, value);
	}

	public int incInt(String key) {
		int v = getInt(key) + 1;
		ints.put(key, v);
		return v;
	}

	public void resetForMorph() {
		cooldowns.clear();
		ints.clear();
		scheduled.clear();
		sneakTimes.clear();
	}
}
