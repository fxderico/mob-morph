package dev.mobmorph.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.mobmorph.Morphs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rabbits, foxes, endermites and silverfish walk on powder snow. */
@Mixin(PowderSnowBlock.class)
public abstract class PowderSnowBlockMixin {
	@ModifyExpressionValue(method = "canEntityWalkOnPowderSnow",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getType()Lnet/minecraft/world/entity/EntityType;"))
	private static EntityType<?> mobmorph$type(EntityType<?> original, @Local(argsOnly = true) Entity entity) {
		if (entity instanceof Player p) {
			LivingEntity s = Morphs.shadow(p);
			if (s != null) return s.getType();
		}
		return original;
	}
}
