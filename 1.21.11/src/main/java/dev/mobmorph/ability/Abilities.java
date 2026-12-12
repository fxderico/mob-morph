package dev.mobmorph.ability;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.entity.EntityType;

public final class Abilities {
	private Abilities() {}

	private static final Map<EntityType<?>, MobAbility> REGISTRY = new HashMap<>();

	public static MobAbility get(EntityType<?> type) {
		return REGISTRY.getOrDefault(type, MobAbility.NONE);
	}

	static void register(EntityType<?> type, MobAbility ability) {
		REGISTRY.put(type, ability);
	}

	/** Adds behaviour to a mob that may already have some. */
	static void extend(EntityType<?> type, Consumer<MobAbility.Builder> more) {
		REGISTRY.put(type, get(type).with(more));
	}

	public static boolean isMount(EntityType<?> type) {
		return Animals.isMount(type);
	}

	public static void bootstrap() {
		Hostile.init();
		Animals.init();
		Bosses.init();
	}
}
