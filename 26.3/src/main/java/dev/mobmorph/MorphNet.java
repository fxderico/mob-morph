package dev.mobmorph;

import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class MorphNet {
	private MorphNet() {}

	/** Server -> client: player {@code entityId} is now morphed into {@code data} (empty = back to normal). */
	public record Sync(int entityId, Optional<MorphData> data) implements CustomPacketPayload {
		public static final Type<Sync> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MobMorph.MOD_ID, "sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Sync::entityId,
			ByteBufCodecs.optional(MorphData.STREAM_CODEC), Sync::data,
			Sync::new
		);

		@Override
		public Type<Sync> type() {
			return TYPE;
		}
	}

	/** Client -> server: the morphed player used an ability. {@code primary} = left click, otherwise right click. */
	public record Ability(boolean primary) implements CustomPacketPayload {
		public static final Type<Ability> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MobMorph.MOD_ID, "ability"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Ability> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Ability::primary,
			Ability::new
		);

		@Override
		public Type<Ability> type() {
			return TYPE;
		}
	}

	/**
	 * Server -> client: animate a morphed player's mob. Non-negative events are vanilla entity events;
	 * negative ones are mod codes (see {@link Morphs} ANIM_* constants) carrying {@code arg}.
	 */
	public record Anim(int entityId, byte event, int arg) implements CustomPacketPayload {
		public static final Type<Anim> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MobMorph.MOD_ID, "anim"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Anim> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Anim::entityId,
			ByteBufCodecs.BYTE, Anim::event,
			ByteBufCodecs.VAR_INT, Anim::arg,
			Anim::new
		);

		@Override
		public Type<Anim> type() {
			return TYPE;
		}
	}

	/** Server -> client: entities the warden-morphed player can "feel" through vibrations (rendered glowing for them only). */
	public record Vibrations(int[] entityIds) implements CustomPacketPayload {
		public static final Type<Vibrations> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MobMorph.MOD_ID, "vibrations"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Vibrations> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).map(
				l -> l.stream().mapToInt(Integer::intValue).toArray(),
				a -> java.util.Arrays.stream(a).boxed().toList()
			), Vibrations::entityIds,
			Vibrations::new
		);

		@Override
		public Type<Vibrations> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Vibrations.TYPE, Vibrations.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Anim.TYPE, Anim.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Ability.TYPE, Ability.CODEC);
	}
}
