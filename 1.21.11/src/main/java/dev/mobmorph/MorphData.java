package dev.mobmorph;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;

/**
 * What a player is morphed into: the mob type plus the mob's saved data (variant, size, age, colour, equipment...).
 */
public record MorphData(EntityType<?> type, CompoundTag tag) {
	public static final Codec<MorphData> CODEC = RecordCodecBuilder.create(i -> i.group(
		BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("type").forGetter(MorphData::type),
		CompoundTag.CODEC.optionalFieldOf("data", new CompoundTag()).forGetter(MorphData::tag)
	).apply(i, MorphData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, MorphData> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.registry(Registries.ENTITY_TYPE), MorphData::type,
		ByteBufCodecs.TRUSTED_COMPOUND_TAG, MorphData::tag,
		MorphData::new
	);
}
