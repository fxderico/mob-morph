package dev.mobmorph.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.mobmorph.Morphs;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Morphed players inherit the mob's biology: water breathing, water sensitivity, effect immunities,
 * undead healing inversion, lava walking, spider climbing, fall-damage immunity...
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	private LivingEntity mobmorph$shadow() {
		return (Object) this instanceof Player p ? Morphs.shadow(p) : null;
	}

	@Inject(method = "canBreatheUnderwater", at = @At("HEAD"), cancellable = true)
	private void mobmorph$breathe(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null) cir.setReturnValue(s.canBreatheUnderwater());
	}

	@Inject(method = "isSensitiveToWater", at = @At("HEAD"), cancellable = true)
	private void mobmorph$water(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null) cir.setReturnValue(s.isSensitiveToWater());
	}

	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void mobmorph$effects(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null) cir.setReturnValue(s.canBeAffected(effect));
	}

	@Inject(method = "isInvertedHealAndHarm", at = @At("HEAD"), cancellable = true)
	private void mobmorph$undead(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null) cir.setReturnValue(s.isInvertedHealAndHarm());
	}

	@Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
	private void mobmorph$fluidWalk(FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null && s.canStandOnFluid(fluid)) cir.setReturnValue(true);
	}

	@Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
	private void mobmorph$climb(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s instanceof Spider && ((LivingEntity) (Object) this).horizontalCollision) cir.setReturnValue(true);
	}

	@ModifyExpressionValue(method = {"calculateFallDamage", "canBreatheUnderwater", "isInvertedHealAndHarm", "hurtServer"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getType()Lnet/minecraft/world/entity/EntityType;"))
	private EntityType<?> mobmorph$type(EntityType<?> original) {
		LivingEntity s = mobmorph$shadow();
		return s != null ? s.getType() : original;
	}
}
