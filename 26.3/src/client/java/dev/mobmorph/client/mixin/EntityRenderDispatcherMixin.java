package dev.mobmorph.client.mixin;

import dev.mobmorph.Morphs;
import dev.mobmorph.client.ClientMorphs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Renders a morphed player as their mob: the player's render state is swapped for the stand-in mob's. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@Shadow public abstract <E extends Entity> EntityRenderState extractEntity(E entity, float partialTick);

	@Inject(method = "extractEntity", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void mobmorph$swap(E entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
		if (ClientMorphs.skipSwap || !(entity instanceof Player player)) return;
		LivingEntity shadow = Morphs.shadow(player);
		if (shadow == null) return;
		ClientMorphs.copyState(player, shadow);
		EntityRenderState state = this.extractEntity(shadow, partialTick);
		Minecraft mc = Minecraft.getInstance();
		if (player != mc.getCameraEntity() && mc.player != null && !player.isInvisibleTo(mc.player)
			&& player.distanceToSqr(mc.player) < (player.isDiscrete() ? 32 * 32 : 64 * 64) && !Minecraft.getInstance().gui.hud.isHidden()) {
			state.nameTag = player.getDisplayName();
			state.nameTagAttachment = shadow.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, shadow.getYRot(partialTick));
		} else {
			state.nameTag = null;
		}
		if (mc.shouldEntityAppearGlowing(player)) {
			state.outlineColor = ARGB.opaque(player.getTeamColor());
		}
		cir.setReturnValue(state);
	}
}
