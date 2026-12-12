package dev.mobmorph.mixin;

import dev.mobmorph.Morphs;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Morphed players take the mob's hitbox and eye height (babies, slime sizes and all). */
@Mixin(Avatar.class)
public abstract class AvatarMixin {
	@Inject(method = "getDefaultDimensions", at = @At("HEAD"), cancellable = true)
	private void mobmorph$dimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
		if ((Object) this instanceof Player player) {
			LivingEntity s = Morphs.shadow(player);
			if (s != null) {
				cir.setReturnValue(((LivingEntityInvoker) s).mobmorph$getDefaultDimensions(Pose.STANDING));
			}
		}
	}
}
