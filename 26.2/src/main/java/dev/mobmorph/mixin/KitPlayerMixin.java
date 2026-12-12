package dev.mobmorph.mixin;

import dev.mobmorph.ability.Kits;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class KitPlayerMixin {
	/** Kit bows/crossbows always have an arrow to fire; real arrows in your inventory are left alone. */
	@Inject(method = "getProjectile", at = @At("HEAD"), cancellable = true)
	private void mobmorph$kitAmmo(ItemStack weapon, CallbackInfoReturnable<ItemStack> cir) {
		if (weapon.getItem() instanceof ProjectileWeaponItem && Kits.isKit(weapon)) {
			cir.setReturnValue(Kits.ammoFor((Player) (Object) this));
		}
	}
}
