package dev.mobmorph.mixin;

import dev.mobmorph.MorphData;
import dev.mobmorph.MorphHolder;
import dev.mobmorph.MorphRuntime;
import dev.mobmorph.MorphTicker;
import dev.mobmorph.Morphs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin extends LivingEntity implements MorphHolder {
	@Unique private @Nullable MorphData mobmorph$morph;
	@Unique private @Nullable LivingEntity mobmorph$shadow;
	@Unique private final MorphRuntime mobmorph$runtime = new MorphRuntime();

	protected PlayerMixin(EntityType<? extends LivingEntity> type, Level level) {
		super(type, level);
	}

	@Override
	public @Nullable MorphData mobmorph$getMorph() {
		return mobmorph$morph;
	}

	@Override
	public void mobmorph$setMorph(@Nullable MorphData data) {
		this.mobmorph$morph = data;
		this.mobmorph$shadow = null;
	}

	@Override
	public void mobmorph$setMorphKeepShadow(MorphData data) {
		this.mobmorph$morph = data;
	}

	@Override
	public @Nullable LivingEntity mobmorph$getShadow() {
		if (mobmorph$morph == null) {
			return null;
		}
		if (mobmorph$shadow == null || mobmorph$shadow.level() != this.level()) {
			mobmorph$shadow = Morphs.createShadow((Player) (Object) this, mobmorph$morph);
		}
		return mobmorph$shadow;
	}

	@Override
	public MorphRuntime mobmorph$runtime() {
		return mobmorph$runtime;
	}

	@Inject(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Player;noPhysics:Z", ordinal = 0, shift = At.Shift.AFTER))
	private void mobmorph$noclip(CallbackInfo ci) {
		if (mobmorph$morph != null && MorphTicker.hasNoclip(mobmorph$morph.type())) {
			this.noPhysics = true;
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mobmorph$tick(CallbackInfo ci) {
		if (mobmorph$morph != null) {
			MorphTicker.commonTick((Player) (Object) this);
			if ((Object) this instanceof ServerPlayer sp) {
				MorphTicker.serverTick(sp);
			}
		}
	}

	@Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
	private void mobmorph$hurtSound(DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
		LivingEntity s = mobmorph$getShadow();
		if (s != null) {
			cir.setReturnValue(((LivingEntityInvoker) s).mobmorph$getHurtSound(source));
		}
	}

	@Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
	private void mobmorph$deathSound(CallbackInfoReturnable<SoundEvent> cir) {
		LivingEntity s = mobmorph$getShadow();
		if (s != null) {
			cir.setReturnValue(((LivingEntityInvoker) s).mobmorph$getDeathSound());
		}
	}

	@Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
	private void mobmorph$stepSound(BlockPos pos, BlockState state, CallbackInfo ci) {
		LivingEntity s = mobmorph$getShadow();
		if (s != null) {
			ci.cancel();
			if (!this.level().isClientSide() && !this.isInWater()) {
				s.setPos(this.getX(), this.getY(), this.getZ());
				((EntityInvoker) s).mobmorph$playStepSound(pos, state);
			}
		}
	}
}
