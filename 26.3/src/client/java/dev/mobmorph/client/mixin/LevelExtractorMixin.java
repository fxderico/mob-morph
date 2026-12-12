package dev.mobmorph.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.mobmorph.client.ClientMorphs;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The local player's HUD/first-person state must stay a real player state; only the world render gets the mob. */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	@WrapOperation(method = "extractPlayerState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
	private EntityRenderState mobmorph$realPlayerState(LevelExtractor self, Entity entity, float partialTick, Operation<EntityRenderState> original) {
		ClientMorphs.skipSwap = true;
		try {
			return original.call(self, entity, partialTick);
		} finally {
			ClientMorphs.skipSwap = false;
		}
	}
}
