package dev.mobmorph.mixin;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityInvoker {
	@Invoker("getHurtSound")
	SoundEvent mobmorph$getHurtSound(DamageSource source);

	@Invoker("getDeathSound")
	SoundEvent mobmorph$getDeathSound();

	@Invoker("getDefaultDimensions")
	EntityDimensions mobmorph$getDefaultDimensions(Pose pose);

	@Accessor("jumping")
	boolean mobmorph$isJumping();
}
