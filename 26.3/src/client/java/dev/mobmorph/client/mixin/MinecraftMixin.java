package dev.mobmorph.client.mixin;

import dev.mobmorph.MorphNet;
import dev.mobmorph.Morphs;
import dev.mobmorph.ability.MobAbility;
import dev.mobmorph.client.ClientMorphs;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Routes empty-handed clicks to the morph's abilities. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Shadow public @Nullable LocalPlayer player;
	@Shadow public @Nullable HitResult hitResult;
	@Shadow public @Nullable MultiPlayerGameMode gameMode;

	private MobAbility mobmorph$ability() {
		if (player == null || !player.getMainHandItem().isEmpty() || player.isSpectator()) return null;
		var s = Morphs.shadow(player);
		return s == null ? null : dev.mobmorph.ability.Abilities.get(s.getType());
	}

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void mobmorph$primary(CallbackInfoReturnable<Boolean> cir) {
		MobAbility a = mobmorph$ability();
		if (a != null && hitResult != null && a.handlesPrimary(hitResult.getType())) {
			ClientPlayNetworking.send(new MorphNet.Ability(true));
			player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void mobmorph$holdPrimary(boolean holding, CallbackInfo ci) {
		MobAbility a = mobmorph$ability();
		if (a != null && a.primaryBlock && hitResult != null && hitResult.getType() == HitResult.Type.BLOCK) {
			if (gameMode != null) gameMode.stopDestroyBlock();
			ci.cancel();
		}
	}

	/** Reached only when no vanilla interaction consumed the click (so doors/chests still work). */
	@Inject(method = "startUseItem", at = @At("TAIL"))
	private void mobmorph$secondary(CallbackInfo ci) {
		MobAbility a = mobmorph$ability();
		if (a == null || !a.hasSecondary || player.isHandsBusy() || gameMode == null || gameMode.isDestroying()) return;
		if (hitResult != null && hitResult.getType() == HitResult.Type.ENTITY && !(((net.minecraft.world.phys.EntityHitResult) hitResult).getEntity() instanceof net.minecraft.world.entity.player.Player)) {
			return; // right-clicking a mob is the morph trigger
		}
		ClientPlayNetworking.send(new MorphNet.Ability(false));
		player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
	}

	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void mobmorph$vibrationGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (ClientMorphs.isVibrating(entity)) cir.setReturnValue(true);
	}
}
