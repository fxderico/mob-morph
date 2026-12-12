package dev.mobmorph.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.mobmorph.Morphs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	private LivingEntity mobmorph$shadow() {
		return (Object) this instanceof Player p ? Morphs.shadow(p) : null;
	}

	/** Vanilla refuses to let anything ride a player; morphed mounts (horses, pigs, striders...) are rideable. */
	@ModifyExpressionValue(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
	private boolean mobmorph$rideMorph(boolean original, Entity vehicle) {
		if (!original && vehicle instanceof Player p) {
			var data = Morphs.get(p);
			return data != null && dev.mobmorph.ability.Abilities.isMount(data.type());
		}
		return original;
	}

	@Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
	private void mobmorph$fire(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null) cir.setReturnValue(s.fireImmune());
	}

	@Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
	private void mobmorph$freeze(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null) cir.setReturnValue(s.canFreeze());
	}

	@Inject(method = "getMaxAirSupply", at = @At("HEAD"), cancellable = true)
	private void mobmorph$air(CallbackInfoReturnable<Integer> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null) cir.setReturnValue(s.getMaxAirSupply());
	}

	@Inject(method = "isPushedByFluid", at = @At("HEAD"), cancellable = true)
	private void mobmorph$fluidPush(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity s = mobmorph$shadow();
		if (s != null && !s.isPushedByFluid()) cir.setReturnValue(false);
	}

	@Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
	private void mobmorph$cobweb(BlockState state, Vec3 speed, CallbackInfo ci) {
		if (mobmorph$shadow() instanceof Spider && state.is(Blocks.COBWEB)) ci.cancel();
	}


	/**
	 * Every entity-type tag check (fall damage immunity, burns in daylight, breathes underwater, smite/bane/impaling
	 * targets, powder snow walkers...) treats a morphed player as the mob it looks like.
	 */
	public boolean is(net.minecraft.tags.TagKey<EntityType<?>> tag) {
		LivingEntity s = mobmorph$shadow();
		return s != null ? s.typeHolder().is(tag) : ((Entity) (Object) this).typeHolder().is(tag);
	}
	// mobmorph$tagAs
}
