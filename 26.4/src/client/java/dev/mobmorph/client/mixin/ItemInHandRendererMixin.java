package dev.mobmorph.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mobmorph.Morphs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mobs have no human arm: hide the first-person empty hand while morphed (held items still show). */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ItemInHandRendererMixin {
	@Inject(method = "submitPlayerArm", at = @At("HEAD"), cancellable = true)
	private void mobmorph$hideArm(PoseStack poseStack, SubmitNodeCollector collector, int light, float f, float g, net.minecraft.world.InteractionHand hand, HumanoidArm arm, net.minecraft.client.renderer.state.level.PlayerRenderState state, CallbackInfo ci) {
		var p = Minecraft.getInstance().player;
		if (p != null && Morphs.isMorphed(p)) ci.cancel();
	}
}
