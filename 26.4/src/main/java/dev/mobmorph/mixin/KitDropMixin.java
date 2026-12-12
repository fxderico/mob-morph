package dev.mobmorph.mixin;

import dev.mobmorph.ability.Kits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mob gear can't be thrown out or dropped on death: it just poofs. */
@Mixin(ServerPlayer.class)
public abstract class KitDropMixin {
	@Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
	private void mobmorph$noDrop(ItemStack stack, boolean randomly, net.minecraft.util.Prediction prediction, CallbackInfoReturnable<ItemEntity> cir) {
		if (Kits.isKit(stack)) cir.setReturnValue(null);
	}
}
