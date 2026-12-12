package dev.mobmorph.mixin;

import dev.mobmorph.ai.MobReactions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Monsters don't pick fights with players disguised as fellow monsters (or as things they don't hunt). */
@Mixin(TargetingConditions.class)
public abstract class TargetingConditionsMixin {
	@Shadow @Final private boolean isCombat;

	@Inject(method = "test", at = @At("HEAD"), cancellable = true)
	private void mobmorph$disguise(ServerLevel level, @Nullable LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
		if (this.isCombat && attacker instanceof Mob mob && target instanceof Player p && MobReactions.ignores(mob, p)) {
			cir.setReturnValue(false);
		}
	}
}
