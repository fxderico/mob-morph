package dev.mobmorph;

import net.minecraft.world.entity.EntityTypes;
import dev.mobmorph.ability.Abilities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.animal.nautilus.Nautilus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;

/** Per-tick behaviour shared by every morph: biology, sounds, boss bars, movement quirks. */
public final class MorphTicker {
	private MorphTicker() {}

	public static final Identifier FREEZE_ID = Identifier.fromNamespaceAndPath(MobMorph.MOD_ID, "frozen");

	public static boolean hasNoclip(EntityType<?> type) {
		return type == EntityTypes.VEX;
	}

	/** Runs on both sides. Only touches movement when this side owns the player's movement (the client for its own player). */
	public static void commonTick(Player player) {
		LivingEntity s = Morphs.shadow(player);
		if (s == null) {
			return;
		}
		if (!player.level().isClientSide()) {
			// Keep the server-side stand-in where the player is, so sounds/particles it emits come from the right place.
			s.setPos(player.getX(), player.getY(), player.getZ());
			s.setYRot(player.getYRot());
			s.setXRot(player.getXRot());
			s.yHeadRot = player.yHeadRot;
			s.yBodyRot = player.yBodyRot;
			s.setOnGround(player.onGround());
		}
		if (!player.isLocalInstanceAuthoritative() || player.getAbilities().flying) {
			return;
		}
		EntityType<?> type = s.getType();
		Vec3 v = player.getDeltaMovement();
		// Chickens and parrots flap their wings to fall slowly.
		if ((type == EntityTypes.CHICKEN || type == EntityTypes.PARROT) && !player.onGround() && v.y < 0.0 && !player.isInWater()) {
			player.setDeltaMovement(v.multiply(1.0, 0.6, 1.0));
		}
		// Slimes and magma cubes can only move by hopping.
		if ((type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE) && player.onGround()
			&& (Math.abs(player.xxa) > 0.01F || Math.abs(player.zza) > 0.01F) && !player.isInWater()) {
			player.jumpFromGround();
		}
		// Rabbits hop too.
		if (type == EntityTypes.RABBIT && player.onGround() && (Math.abs(player.xxa) > 0.01F || Math.abs(player.zza) > 0.01F)) {
			player.jumpFromGround();
		}
	}

	public static void serverTick(ServerPlayer player) {
		LivingEntity s = Morphs.shadow(player);
		if (s == null) {
			return;
		}
		MorphRuntime rt = Morphs.runtime(player);
		ServerLevel level = player.level();

		rt.runScheduled(level.getServer().getTickCount());
		if (Morphs.shadow(player) != s) {
			return; // a scheduled action changed or ended the morph
		}
		ambientSound(player, s, rt);
		if (!player.isCreative() && !player.isSpectator()) {
			sunBurn(player, s, level);
			dryOut(player, s, rt);
		}
		bossBar(player, s, rt);
		try {
			Abilities.get(s.getType()).tick(player, s);
			if (player.tickCount % 20 == 0) dev.mobmorph.ability.Kits.refill(player, s);
		} catch (Throwable t) {
			MobMorph.LOGGER.error("Ability tick failed for {}", s.getType(), t);
		}
	}

	private static void ambientSound(ServerPlayer player, LivingEntity s, MorphRuntime rt) {
		if (!(s instanceof Mob mob) || player.isSpectator() || !player.isAlive()) {
			return;
		}
		int t = rt.getInt("ambient");
		if (player.getRandom().nextInt(1000) < t) {
			rt.setInt("ambient", -mob.getAmbientSoundInterval());
			if (!player.isShiftKeyDown()) {
				mob.playAmbientSound();
			}
		} else {
			rt.setInt("ambient", t + 1);
		}
	}

	/** Zombies, skeletons, phantoms, drowned... catch fire in daylight unless something is on their head. */
	private static void sunBurn(ServerPlayer player, LivingEntity s, ServerLevel level) {
		if (!s.getType().builtInRegistryHolder().is(EntityTypeTags.BURN_IN_DAYLIGHT) || player.fireImmune()) {
			return;
		}
		if (!level.environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, player.position())) {
			return;
		}
		float light = player.getLightLevelDependentMagicValue();
		BlockPos eye = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
		boolean wet = player.isInWaterOrRain() || player.isInPowderSnow || player.wasInPowderSnow;
		if (light > 0.5F && player.getRandom().nextFloat() * 30.0F < (light - 0.4F) * 2.0F && !wet && level.canSeeSky(eye)) {
			ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
			if (!helmet.isEmpty()) {
				if (helmet.isDamageableItem()) {
					helmet.hurtAndBreak(player.getRandom().nextInt(2), player, EquipmentSlot.HEAD);
				}
			} else {
				player.igniteForSeconds(8.0F);
			}
		}
	}

	/** Fish, squid, axolotls, dolphins and nautiluses dry out / suffocate out of water. */
	private static void dryOut(ServerPlayer player, LivingEntity s, MorphRuntime rt) {
		ServerLevel level = player.level();
		if (s instanceof Dolphin) {
			int moist = rt.ints.containsKey("moist") ? rt.getInt("moist") : 2400;
			if (player.isInWaterOrRain()) {
				moist = 2400;
			} else if (--moist <= 0) {
				moist = 0;
				player.hurtServer(level, player.damageSources().dryOut(), 1.0F);
			}
			rt.setInt("moist", moist);
			return;
		}
		boolean aquatic = s instanceof WaterAnimal || s instanceof Axolotl || s instanceof Nautilus
			|| (s instanceof AgeableWaterCreature && !(s instanceof Dolphin));
		if (!aquatic) {
			return;
		}
		boolean wet = s instanceof Axolotl ? player.isInWaterOrRain() : player.isInWater();
		int max = s.getMaxAirSupply();
		int air = rt.ints.containsKey("air") ? rt.getInt("air") : max;
		if (wet) {
			air = max;
		} else {
			air--;
			if (air <= -20) {
				air = 0;
				player.hurtServer(level, s instanceof Axolotl || s instanceof Nautilus ? player.damageSources().dryOut() : player.damageSources().drown(), 2.0F);
			}
		}
		rt.setInt("air", air);
		player.setAirSupply(Math.max(air, 0));
	}

	private static void bossBar(ServerPlayer player, LivingEntity s, MorphRuntime rt) {
		EntityType<?> type = s.getType();
		boolean boss = type == EntityTypes.WITHER || type == EntityTypes.ENDER_DRAGON;
		if (!boss) {
			return;
		}
		if (rt.bossBar == null) {
			rt.bossBar = new ServerBossEvent(java.util.UUID.randomUUID(),
				Component.empty().append(player.getDisplayName()).append(" (").append(s.getType().getDescription()).append(")"),
				type == EntityTypes.WITHER ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.PINK,
				BossEvent.BossBarOverlay.PROGRESS
			);
			if (type == EntityTypes.WITHER) {
				rt.bossBar.setDarkenScreen(true);
			} else {
				rt.bossBar.setPlayBossMusic(true);
				rt.bossBar.setCreateWorldFog(true);
			}
		}
		rt.bossBar.setProgress(player.getHealth() / player.getMaxHealth());
		if (player.tickCount % 10 == 0) {
			for (ServerPlayer other : player.level().players()) {
				boolean near = other.distanceToSqr(player) < 64 * 64 * (type == EntityTypes.ENDER_DRAGON ? 4 : 1);
				if (near) {
					rt.bossBar.addPlayer(other);
				} else {
					rt.bossBar.removePlayer(other);
				}
			}
		}
	}

	/** Locks the player in place (shulker, frozen creaking, oxidised copper golem statue...). Attribute changes sync to the client. */
	public static void setFrozen(ServerPlayer player, boolean frozen) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
		if (frozen) {
			AttributeModifier stop = new AttributeModifier(FREEZE_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			if (speed != null && !speed.hasModifier(FREEZE_ID)) speed.addTransientModifier(stop);
			if (jump != null && !jump.hasModifier(FREEZE_ID)) jump.addTransientModifier(stop);
		} else {
			if (speed != null) speed.removeModifier(FREEZE_ID);
			if (jump != null) jump.removeModifier(FREEZE_ID);
		}
	}
}
