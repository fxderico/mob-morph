package dev.mobmorph.client;

import dev.mobmorph.MorphNet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class MobMorphClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(MorphNet.Sync.TYPE, (payload, ctx) -> ClientMorphs.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(MorphNet.Vibrations.TYPE, (payload, ctx) -> ClientMorphs.receiveVibrations(payload));
		ClientPlayNetworking.registerGlobalReceiver(MorphNet.Anim.TYPE, (payload, ctx) -> ClientMorphs.receiveAnim(payload));
		ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> ClientMorphs.onEntityLoad(entity));
		ClientTickEvents.END_LEVEL_TICK.register(ClientMorphs::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientMorphs.clear());
	}
}
