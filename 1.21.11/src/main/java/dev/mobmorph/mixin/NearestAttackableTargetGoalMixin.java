package dev.mobmorph.mixin;

import dev.mobmorph.ai.MobReactions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wolves hunt skeleton-players, golems hunt monster-players, foxes hunt chicken-players... */
@Mixin(NearestAttackableTargetGoal.class)
public abstract class NearestAttackableTargetGoalMixin extends TargetGoal {
	@Shadow @Final protected Class<?> targetType;
	@Shadow protected @Nullable LivingEntity target;

	@Shadow protected abstract TargetingConditions getTargetConditions();
	@Shadow protected abstract AABB getTargetSearchArea(double d);

	private NearestAttackableTargetGoalMixin(Mob mob, boolean bl) {
		super(mob, bl);
	}

	@Inject(method = "findTarget", at = @At("TAIL"))
	private void mobmorph$findMorph(CallbackInfo ci) {
		if (this.target != null || this.targetType.isAssignableFrom(Player.class)) return;
		Player p = MobReactions.findMorphTarget(this.mob, this.targetType, this.getTargetConditions(), this.getTargetSearchArea(this.getFollowDistance()));
		if (p != null) this.target = p;
	}
}
