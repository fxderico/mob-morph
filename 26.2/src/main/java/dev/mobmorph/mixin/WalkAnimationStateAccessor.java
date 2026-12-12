package dev.mobmorph.mixin;

import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WalkAnimationState.class)
public interface WalkAnimationStateAccessor {
	@Accessor("speedOld") float mobmorph$getSpeedOld();
	@Accessor("speedOld") void mobmorph$setSpeedOld(float v);
	@Accessor("position") float mobmorph$getPosition();
	@Accessor("position") void mobmorph$setPosition(float v);
	@Accessor("positionScale") float mobmorph$getPositionScale();
	@Accessor("positionScale") void mobmorph$setPositionScale(float v);
}
