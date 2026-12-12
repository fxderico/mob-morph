package dev.mobmorph.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityInvoker {
	@Invoker("playStepSound")
	void mobmorph$playStepSound(BlockPos pos, BlockState state);

	@Invoker("setSharedFlag")
	void mobmorph$setSharedFlag(int flag, boolean value);
}
