package dev.mobmorph.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.mobmorph.MorphData;
import dev.mobmorph.Morphs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.sensing.VillagerHostilesSensor;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Villagers panic at players disguised as zombies, illagers, ravagers... */
@Mixin(VillagerHostilesSensor.class)
public abstract class VillagerHostilesSensorMixin {
	@WrapOperation(method = {"isHostile", "isClose"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/LivingEntity;getType()Lnet/minecraft/world/entity/EntityType;"))
	private EntityType<?> mobmorph$morphType(LivingEntity entity, Operation<EntityType<?>> original) {
		if (entity instanceof Player p) {
			MorphData data = Morphs.get(p);
			if (data != null) return data.type();
		}
		return original.call(entity);
	}
}
