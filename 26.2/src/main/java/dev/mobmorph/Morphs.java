package dev.mobmorph;

import net.minecraft.world.entity.EntityTypes;
import dev.mobmorph.ability.Abilities;
import dev.mobmorph.ability.MobAbility;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jspecify.annotations.Nullable;

public final class Morphs {
	private Morphs() {}

	public static final AttachmentType<MorphData> MORPH = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(MobMorph.MOD_ID, "morph"),
		b -> b.persistent(MorphData.CODEC)
	);

	public static final Identifier MODIFIER_ID = Identifier.fromNamespaceAndPath(MobMorph.MOD_ID, "morph");

	/** Bosses: only operators (permission level 2+) can morph into these. */
	public static final Set<EntityType<?>> BOSSES = Set.of(EntityTypes.WITHER, EntityTypes.ENDER_DRAGON, EntityTypes.WARDEN, EntityTypes.ELDER_GUARDIAN);

	/** NBT keys stripped from a captured mob: position/state that must not carry over, plus heavy data the look doesn't need. */
	private static final Set<String> STRIPPED_KEYS = Set.of(
		"Pos", "Motion", "Rotation", "UUID", "fall_distance", "FallDistance", "Fire", "Air", "OnGround", "PortalCooldown",
		"Invulnerable", "Passengers", "leash", "Leash", "Brain", "HurtTime", "HurtByTimestamp", "DeathTime", "AbsorptionAmount",
		"active_effects", "sleeping_pos", "Offers", "Gossips", "Inventory", "Items", "LastRestock", "RestocksToday", "LastGossipDecay",
		"AngerTime", "angry_at", "anger_end_time", "hive_pos", "flower_pos", "home_pos", "Tags", "Owner", "Sitting", "Health",
		"PersistenceRequired", "Leashed", "CanPickUpLoot", "LeftHanded", "NoAI", "Silent", "data", "Trusted", "Invul",
		"DragonPhase", "DragonDeathTime", "home_radius", "listener", "anger", "ticks_since_last_interaction", "NoGravity"
	);

	// ---------------------------------------------------------------- shadow entity

	/** Builds the stand-in mob for a player from morph data. Works on both logical sides. */
	public static @Nullable LivingEntity createShadow(Player player, MorphData data) {
		Entity e;
		try {
			e = data.type().create(player.level(), new net.minecraft.world.entity.EntitySpawnRequest(EntitySpawnReason.LOAD, true));
		} catch (Throwable t) {
			MobMorph.LOGGER.warn("Could not create morph entity {}", data.type(), t);
			return null;
		}
		if (!(e instanceof LivingEntity living)) {
			return null;
		}
		if (!data.tag().isEmpty()) {
			try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(MobMorph.LOGGER)) {
				living.load(TagValueInput.create(reporter, player.registryAccess(), data.tag()));
			} catch (Throwable t) {
				MobMorph.LOGGER.debug("Partial morph data load for {}", data.type(), t);
			}
		}
		living.setId(-1_000_000 - player.getId());
		living.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
		living.setNoGravity(true);
		return living;
	}

	/** Serializes a living mob's look/variant data into morph data. */
	public static MorphData capture(LivingEntity mob) {
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
		mob.saveWithoutId(out);
		CompoundTag tag = out.buildResult();
		for (String key : STRIPPED_KEYS) {
			tag.remove(key);
		}
		return new MorphData(mob.getType(), tag);
	}

	public static @Nullable MorphData get(Player player) {
		return ((MorphHolder) player).mobmorph$getMorph();
	}

	public static @Nullable LivingEntity shadow(Player player) {
		return ((MorphHolder) player).mobmorph$getShadow();
	}

	public static MorphRuntime runtime(Player player) {
		return ((MorphHolder) player).mobmorph$runtime();
	}

	public static boolean isMorphed(Player player) {
		return get(player) != null;
	}

	public static boolean isMorphedAs(Player player, EntityType<?> type) {
		MorphData d = get(player);
		return d != null && d.type() == type;
	}

	public static boolean canMorphInto(ServerPlayer player, EntityType<?> type) {
		if (type == EntityTypes.PLAYER || type == EntityTypes.ARMOR_STAND || type == EntityTypes.MANNEQUIN) {
			return false;
		}
		if (BOSSES.contains(type)) {
			return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
		}
		return true;
	}

	// ---------------------------------------------------------------- morph / unmorph

	public static boolean morph(ServerPlayer player, MorphData data) {
		MorphHolder holder = (MorphHolder) player;
		LivingEntity old = holder.mobmorph$getShadow();
		if (old != null) {
			Abilities.get(old.getType()).onUnmorph(player, old);
		}

		float healthFraction = player.getHealth() / player.getMaxHealth();
		dev.mobmorph.ability.Kits.strip(player);
		clearModifiers(player);
		MorphTicker.setFrozen(player, false);
		player.noPhysics = false;
		holder.mobmorph$setMorph(data);
		holder.mobmorph$runtime().resetForMorph();
		LivingEntity shadow = holder.mobmorph$getShadow();
		if (shadow == null) {
			holder.mobmorph$setMorph(null);
			restoreAbilities(player);
			return false;
		}

		applyAttributes(player, shadow);
		applyFlight(player, shadow);
		player.setHealth(Math.max(1.0F, healthFraction * player.getMaxHealth()));
		player.setAttached(MORPH, data);
		Abilities.get(data.type()).onMorph(player, shadow);
		dev.mobmorph.ability.Kits.give(player, shadow);
		player.refreshDimensions();
		sync(player);
		poof(player);
		return true;
	}

	public static void unmorph(ServerPlayer player) {
		MorphHolder holder = (MorphHolder) player;
		LivingEntity shadow = holder.mobmorph$getShadow();
		if (shadow != null) {
			Abilities.get(shadow.getType()).onUnmorph(player, shadow);
		}
		MorphRuntime rt = holder.mobmorph$runtime();
		if (rt.bossBar != null) {
			rt.bossBar.removeAllPlayers();
			rt.bossBar = null;
		}
		float healthFraction = player.getHealth() / player.getMaxHealth();
		clearModifiers(player);
		MorphTicker.setFrozen(player, false);
		holder.mobmorph$setMorph(null);
		rt.resetForMorph();
		dev.mobmorph.ability.Kits.strip(player);
		player.removeAttached(MORPH);
		restoreAbilities(player);
		player.noPhysics = false;
		player.setHealth(Math.max(1.0F, healthFraction * player.getMaxHealth()));
		player.refreshDimensions();
		sync(player);
		poof(player);
	}

	/** Swap the morph for another mob while keeping the player "inside" (conversions: zombie -> drowned, villager -> witch...). */
	public static void convert(ServerPlayer player, EntityType<?> to, @Nullable CompoundTag keep) {
		MorphData data = new MorphData(to, keep == null ? new CompoundTag() : keep);
		morph(player, data);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	/** Re-saves the server shadow (after an ability changed it: carried block, sheared, charged...) and pushes it to clients. */
	public static void resyncFromShadow(ServerPlayer player) {
		LivingEntity shadow = shadow(player);
		if (shadow == null) {
			return;
		}
		MorphData data = capture(shadow);
		MorphHolder holder = (MorphHolder) player;
		holder.mobmorph$setMorphKeepShadow(data);
		player.setAttached(MORPH, data);
		sync(player);
	}

	/** Edits the morph's saved data (flags like sheared/charged/stung), reloads the shadow and pushes to clients. */
	public static void updateTag(ServerPlayer player, java.util.function.Consumer<CompoundTag> edit) {
		MorphData data = get(player);
		LivingEntity shadow = shadow(player);
		if (data == null || shadow == null) return;
		CompoundTag tag = capture(shadow).tag();
		edit.accept(tag);
		MorphData next = new MorphData(data.type(), tag);
		((MorphHolder) player).mobmorph$setMorphKeepShadow(next);
		try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(MobMorph.LOGGER)) {
			shadow.load(TagValueInput.create(reporter, player.registryAccess(), tag));
		}
		shadow.setNoGravity(true);
		player.setAttached(MORPH, next);
		player.refreshDimensions();
		sync(player);
	}

	/** Plays a one-shot animation (vanilla entity event id) on this player's mob for everyone who can see it. */
	public static void animate(ServerPlayer player, int event) {
		animate(player, event, 0);
	}

	public static final int ANIM_CREEPY = -1, ANIM_BEAM_TARGET = -2, ANIM_POSE = -3, ANIM_SPELL = -4, ANIM_STANDING = -5,
		ANIM_PEEK = -6, ANIM_DRINKING = -7, ANIM_GLOW_FOR_SELF = -8, ANIM_GHAST_CHARGE = -9;

	/** Forces the player's mob into a pose for a while (breeze shooting, warden roaring, frog tongue...). */
	public static void pose(ServerPlayer player, net.minecraft.world.entity.Pose pose, int ticks) {
		animate(player, ANIM_POSE, pose.ordinal() | (ticks << 8));
	}

	public static void animate(ServerPlayer player, int event, int arg) {
		MorphNet.Anim payload = new MorphNet.Anim(player.getId(), (byte) event, arg);
		if (ServerPlayNetworking.canSend(player, MorphNet.Anim.TYPE)) ServerPlayNetworking.send(player, payload);
		for (ServerPlayer other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, MorphNet.Anim.TYPE)) ServerPlayNetworking.send(other, payload);
		}
	}

	private static void poof(ServerPlayer player) {
		ServerLevel level = player.level();
		level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + player.getBbHeight() / 2, player.getZ(), 30,
			player.getBbWidth() / 2, player.getBbHeight() / 2, player.getBbWidth() / 2, 0.02);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	// ---------------------------------------------------------------- stats

	private static void clearModifiers(ServerPlayer player) {
		for (Holder<Attribute> attr : BuiltInRegistries.ATTRIBUTE.asHolderIdMap()) {
			AttributeInstance inst = player.getAttribute(attr);
			if (inst != null) {
				inst.removeModifier(MODIFIER_ID);
			}
		}
	}

	private static final Set<Holder<Attribute>> SKIPPED_ATTRIBUTES = Set.of(
		Attributes.SCALE, Attributes.FOLLOW_RANGE, Attributes.TEMPT_RANGE, Attributes.SPAWN_REINFORCEMENTS_CHANCE,
		Attributes.WAYPOINT_RECEIVE_RANGE, Attributes.WAYPOINT_TRANSMIT_RANGE, Attributes.LUCK, Attributes.CAMERA_DISTANCE
	);

	/** Copies every attribute the mob has onto the player (health, armor, damage, knockback resistance, step height, jump...). */
	public static void applyAttributes(ServerPlayer player, LivingEntity shadow) {
		for (Holder<Attribute> attr : BuiltInRegistries.ATTRIBUTE.asHolderIdMap()) {
			if (SKIPPED_ATTRIBUTES.contains(attr) || !shadow.getAttributes().hasAttribute(attr)) {
				continue;
			}
			AttributeInstance inst = player.getAttribute(attr);
			if (inst == null) {
				continue;
			}
			double target = shadow.getAttributeValue(attr);
			if (attr == Attributes.MOVEMENT_SPEED) {
				target = playerSpeedFor(shadow, target);
			}
			double delta = target - inst.getBaseValue();
			if (Math.abs(delta) > 1.0E-6) {
				inst.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER_ID, delta, AttributeModifier.Operation.ADD_VALUE));
			}
		}
		// Mobs have no "fist": if a mob has no attack damage attribute it hits like a bare hand.
	}

	/**
	 * Mob AI walks with (speed attribute x goal multiplier); a typical land mob is 0.25 where a walking player is 0.1.
	 * Mounts (horses, camels, striders...) use their attribute directly when ridden, so they map 1:1.
	 */
	private static double playerSpeedFor(LivingEntity shadow, double mobSpeed) {
		if (shadow instanceof AbstractHorse || shadow.getType() == EntityTypes.STRIDER || shadow.getType() == EntityTypes.HAPPY_GHAST
			|| shadow.getType() == EntityTypes.NAUTILUS || shadow.getType() == EntityTypes.ZOMBIE_NAUTILUS) {
			return mobSpeed;
		}
		return mobSpeed * 0.1 / 0.25;
	}

	// ---------------------------------------------------------------- flight

	public static float flightSpeed(EntityType<?> type) {
		if (type == EntityTypes.ENDER_DRAGON) return 0.1F;
		if (type == EntityTypes.PHANTOM) return 0.07F;
		if (type == EntityTypes.VEX) return 0.06F;
		if (type == EntityTypes.BAT || type == EntityTypes.PARROT || type == EntityTypes.ALLAY || type == EntityTypes.WITHER) return 0.05F;
		if (type == EntityTypes.BEE) return 0.045F;
		if (type == EntityTypes.HAPPY_GHAST) return 0.035F;
		if (type == EntityTypes.BLAZE || type == EntityTypes.GHAST) return 0.03F;
		return 0.0F;
	}

	public static boolean canFly(EntityType<?> type) {
		return flightSpeed(type) > 0.0F;
	}

	private static void applyFlight(ServerPlayer player, LivingEntity shadow) {
		restoreAbilities(player);
		float speed = flightSpeed(shadow.getType());
		if (speed > 0.0F) {
			player.getAbilities().mayfly = true;
			player.getAbilities().setFlyingSpeed(speed);
			player.onUpdateAbilities();
		}
	}

	private static void restoreAbilities(ServerPlayer player) {
		boolean wasFlying = player.getAbilities().flying;
		player.gameMode.getGameModeForPlayer().updatePlayerAbilities(player.getAbilities());
		player.getAbilities().setFlyingSpeed(0.05F);
		if (!player.getAbilities().mayfly) {
			player.getAbilities().flying = false;
		} else {
			player.getAbilities().flying = wasFlying;
		}
		player.onUpdateAbilities();
	}

	// ---------------------------------------------------------------- sync

	public static void sync(ServerPlayer player) {
		MorphNet.Sync payload = new MorphNet.Sync(player.getId(), Optional.ofNullable(get(player)));
		if (ServerPlayNetworking.canSend(player, MorphNet.Sync.TYPE)) {
			ServerPlayNetworking.send(player, payload);
		}
		for (ServerPlayer other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, MorphNet.Sync.TYPE)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
	}

	public static void sendTo(ServerPlayer viewer, ServerPlayer morphed) {
		MorphData data = get(morphed);
		if (data != null && ServerPlayNetworking.canSend(viewer, MorphNet.Sync.TYPE)) {
			ServerPlayNetworking.send(viewer, new MorphNet.Sync(morphed.getId(), Optional.of(data)));
		}
	}

	/** Restores a saved morph when the player logs in. */
	public static void restore(ServerPlayer player) {
		MorphData saved = player.getAttached(MORPH);
		if (saved != null && BuiltInRegistries.ENTITY_TYPE.containsKey(BuiltInRegistries.ENTITY_TYPE.getKey(saved.type()))) {
			morph(player, saved);
		}
	}

	public static void notify(ServerPlayer player, Component msg) {
		player.sendOverlayMessage(msg);
	}

	/** The single place mob abilities are looked up. */
	public static MobAbility ability(Player player) {
		LivingEntity s = shadow(player);
		return s == null ? MobAbility.NONE : Abilities.get(s.getType());
	}
}
