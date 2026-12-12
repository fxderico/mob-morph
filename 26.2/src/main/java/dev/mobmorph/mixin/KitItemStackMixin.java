package dev.mobmorph.mixin;

import dev.mobmorph.ability.Kits;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mob gear never wears out, and disappears in the hands of anyone who isn't that mob. */
@Mixin(ItemStack.class)
public abstract class KitItemStackMixin {
	@Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
		at = @At("HEAD"), cancellable = true)
	private void mobmorph$unbreakable(int amount, ServerLevel level, @Nullable ServerPlayer player, Consumer<Item> onBreak, CallbackInfo ci) {
		if (Kits.isKit((ItemStack) (Object) this)) ci.cancel();
	}

	@Inject(method = "inventoryTick", at = @At("HEAD"), cancellable = true)
	private void mobmorph$expire(Level level, Entity entity, @Nullable EquipmentSlot slot, CallbackInfo ci) {
		ItemStack self = (ItemStack) (Object) this;
		if (!level.isClientSide() && !Kits.stillValid(self, entity)) {
			self.setCount(0);
			ci.cancel();
		}
	}
}
