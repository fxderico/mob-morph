package dev.mobmorph.mixin;

import dev.mobmorph.MobMorph;
import dev.mobmorph.MorphRuntime;
import dev.mobmorph.Morphs;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Detects sneak key presses (works while flying/swimming/riding too) for the 10-taps unmorph. Holding counts once. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
	@Shadow public ServerPlayer player;

	@Inject(method = "handlePlayerInput", at = @At("TAIL"))
	private void mobmorph$sneak(ServerboundPlayerInputPacket packet, CallbackInfo ci) {
		MorphRuntime rt = Morphs.runtime(player);
		boolean sneak = packet.input().shift();
		if (sneak && !rt.lastSneakInput) {
			MobMorph.onSneakPressed(player);
		}
		rt.lastSneakInput = sneak;
	}
}
