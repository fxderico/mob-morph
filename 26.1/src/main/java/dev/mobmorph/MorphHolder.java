package dev.mobmorph;

import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** Duck interface mixed into {@link net.minecraft.world.entity.player.Player}. */
public interface MorphHolder {
	@Nullable MorphData mobmorph$getMorph();

	/** Sets the morph data and discards the cached shadow entity so it gets rebuilt. */
	void mobmorph$setMorph(@Nullable MorphData data);

	/** Replaces the morph data but keeps the existing shadow (used after an ability mutated the shadow itself). */
	void mobmorph$setMorphKeepShadow(MorphData data);

	/** The mob instance that stands in for this player: rendered on the client, queried for behaviour on both sides. */
	@Nullable LivingEntity mobmorph$getShadow();

	MorphRuntime mobmorph$runtime();
}
