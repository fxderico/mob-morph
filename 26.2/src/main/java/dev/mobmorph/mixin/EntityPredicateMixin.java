package dev.mobmorph.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.mobmorph.Morphs;
import net.minecraft.advancements.predicates.entity.EntityTypePredicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Smite, Bane of Arthropods, Impaling etc. treat a morphed player as the mob they look like. */
@Mixin(EntityTypePredicate.class)
public abstract class EntityPredicateMixin {
	@ModifyExpressionValue(method = "matches(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;typeHolder()Lnet/minecraft/core/Holder;"))
	private net.minecraft.core.Holder<EntityType<?>> mobmorph$type(net.minecraft.core.Holder<EntityType<?>> original, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Entity entity) {
		if (entity instanceof Player p) {
			LivingEntity s = Morphs.shadow(p);
			if (s != null) return s.typeHolder();
		}
		return original;
	}
}
