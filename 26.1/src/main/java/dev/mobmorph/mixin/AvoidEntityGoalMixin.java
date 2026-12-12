package dev.mobmorph.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.mobmorph.ai.MobReactions;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Creepers run from cat-players, skeletons from wolf-players, rabbits from wolf-players... */
@Mixin(AvoidEntityGoal.class)
public abstract class AvoidEntityGoalMixin<T extends LivingEntity> {
	@Shadow @Final protected PathfinderMob mob;
	@Shadow @Final protected Class<T> avoidClass;
	@Shadow @Final protected float maxDist;

	@ModifyExpressionValue(method = "canUse", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
	private List<T> mobmorph$addMorphs(List<T> found) {
		AABB area = this.mob.getBoundingBox().inflate(this.maxDist, 3.0, this.maxDist);
		return MobReactions.withMorphs(found, this.avoidClass, this.mob, area);
	}
}
