package dev.mobmorph.client.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the morph shadow mirror the player's arm swing exactly. */
@Mixin(LivingEntity.SwingState.class)
public interface SwingStateAccessor {
	@Accessor("currentSwing") LivingEntity.SwingDescription mobmorph$getCurrentSwing();
	@Accessor("currentSwing") void mobmorph$setCurrentSwing(LivingEntity.SwingDescription swing);
	@Accessor("ticks") int mobmorph$getTicks();
	@Accessor("ticks") void mobmorph$setTicks(int ticks);
	@Accessor("oldAnimation") float mobmorph$getOldAnimation();
	@Accessor("oldAnimation") void mobmorph$setOldAnimation(float value);
	@Accessor("animation") float mobmorph$getAnimation();
	@Accessor("animation") void mobmorph$setAnimation(float value);
}
