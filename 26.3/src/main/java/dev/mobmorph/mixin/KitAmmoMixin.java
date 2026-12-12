package dev.mobmorph.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.mobmorph.ability.Kits;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A mob's bow/crossbow fires without using up arrows (and the arrows can't be picked up), like the mob's own. */
@Mixin(ProjectileWeaponItem.class)
public abstract class KitAmmoMixin {
	@ModifyExpressionValue(method = "useAmmo", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/LivingEntity;hasInfiniteMaterials()Z"))
	private static boolean mobmorph$endless(boolean original, ItemStack weapon, ItemStack ammo, LivingEntity shooter, boolean extra) {
		return original || Kits.isKit(weapon);
	}
}
