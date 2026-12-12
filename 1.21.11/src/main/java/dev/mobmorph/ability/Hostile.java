package dev.mobmorph.ability;

import static dev.mobmorph.ability.Abilities.register;

import dev.mobmorph.MorphData;
import dev.mobmorph.Morphs;
import dev.mobmorph.MorphTicker;
import dev.mobmorph.mixin.AbstractSkeletonInvoker;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.BreezeWindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Monsters. */
final class Hostile {
	private Hostile() {}

	static void init() {
		zombies();
		skeletons();
		creeper();
		spiders();
		enderman();
		silverfish();
		slimes();
		blaze();
		ghast();
		witch();
		illagers();
		ravager();
		guardians();
		shulker();
		breeze();
		piglins();
		creaking();
		warden();
		simple();
	}

	// ------------------------------------------------------------------ zombies

	private static void zombies() {
		MobAbility.Builder zombie = MobAbility.builder()
			.help("Kill villagers to infect them  |  Stay underwater too long and you become a Drowned")
			.onHit(Hostile::infectVillager)
			.tick(convertAfter("underwater", p -> p.isUnderWater(), 600, EntityType.DROWNED));
		register(EntityType.ZOMBIE, zombie.build());

		register(EntityType.HUSK, MobAbility.builder()
			.help("Your hits make people hungry  |  You don't burn in the sun  |  Stay underwater and you become a Zombie")
			.onHit((p, s, t) -> Kit.effect(t, MobEffects.HUNGER, 140 * difficultyScale(p), 0, p))
			.onHit(Hostile::infectVillager)
			.tick(convertAfter("underwater", p -> p.isUnderWater(), 600, EntityType.ZOMBIE))
			.build());

		register(EntityType.DROWNED, MobAbility.builder()
			.help("Right click: throw your trident (if you hold one)")
			.secondary((p, s, hit) -> {
				if (!s.getMainHandItem().is(Items.TRIDENT) || !Kit.cd(p, "trident", 40)) return;
				ThrownTrident trident = new ThrownTrident(p.level(), p, new ItemStack(Items.TRIDENT));
				trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
				Kit.shoot(p, trident, 1.6F, 2.0F);
				Kit.sound(p, SoundEvents.DROWNED_SHOOT, 1.0F, 1.0F);
			})
			.onHit(Hostile::infectVillager)
			.build());

		register(EntityType.ZOMBIE_VILLAGER, MobAbility.builder()
			.help("Get Weakness, then eat a golden apple to start curing")
			.onHit(Hostile::infectVillager)
			.tick((p, s) -> {
				if (!p.isUsingItem() || !p.getUseItem().is(Items.GOLDEN_APPLE) || p.getUseItemRemainingTicks() != 1) return;
				if (!p.hasEffect(MobEffects.WEAKNESS) || Morphs.runtime(p).getInt("cure") > 0) return;
				int time = 3600 + p.getRandom().nextInt(2401);
				Morphs.runtime(p).setInt("cure", time);
				p.removeEffect(MobEffects.WEAKNESS);
				Kit.selfEffect(p, MobEffects.STRENGTH, time, Math.max(p.level().getDifficulty().getId() - 1, 0));
				Kit.sound(p, SoundEvents.ZOMBIE_VILLAGER_CURE, 1.0F, 1.0F);
				Kit.tell(p, "Curing... (" + time / 20 + "s)");
			})
			.tick((p, s) -> {
				int left = Morphs.runtime(p).getInt("cure");
				if (left <= 0) return;
				Morphs.runtime(p).setInt("cure", left - 1);
				if (left % 20 == 0) Kit.particles(p.level(), ParticleTypes.HAPPY_VILLAGER, p.position().add(0, 1.5, 0), 3, 0.4, 0);
				if (left == 1) Morphs.convert(p, EntityType.VILLAGER, Morphs.capture(s).tag());
			})
			.build());

		register(EntityType.ZOMBIFIED_PIGLIN, MobAbility.builder().help("Gold-loving piglins are your friends").build());
	}

	private static int difficultyScale(ServerPlayer p) {
		return Math.max(1, p.level().getDifficulty().getId());
	}

	/** Zombies turn villagers they kill into zombie villagers (always on Hard, half the time on Normal). */
	private static void infectVillager(ServerPlayer p, LivingEntity s, Entity target) {
		if (!(target instanceof Villager villager) || villager.isAlive() && !villager.isDeadOrDying()) return;
		ServerLevel level = p.level();
		Difficulty d = level.getDifficulty();
		if (d == Difficulty.EASY || d == Difficulty.PEACEFUL || d == Difficulty.NORMAL && p.getRandom().nextBoolean()) return;
		villager.convertTo(EntityType.ZOMBIE_VILLAGER, ConversionParams.single(villager, true, true), (ZombieVillager zv) -> {
			zv.finalizeSpawn(level, level.getCurrentDifficultyAt(zv.blockPosition()), EntitySpawnReason.CONVERSION, new Zombie.ZombieGroupData(false, true));
			zv.setVillagerData(villager.getVillagerData());
			zv.setGossips(villager.getGossips().copy());
			zv.setTradeOffers(villager.getOffers().copy());
			zv.setVillagerXp(villager.getVillagerXp());
			level.levelEvent(null, 1026, zv.blockPosition(), 0);
		});
	}

	/** Counts ticks while {@code condition} holds; past {@code ticks} the morph turns into {@code into}. */
	static MobAbility.Tick convertAfter(String key, java.util.function.Predicate<ServerPlayer> condition, int ticks, EntityType<?> into) {
		return (p, s) -> {
			var rt = Morphs.runtime(p);
			if (!condition.test(p)) {
				rt.setInt(key, 0);
				return;
			}
			int t = rt.incInt(key);
			if (t == ticks - 100) Kit.tell(p, "You're starting to change...");
			if (t > ticks - 100 && t % 10 == 0) Kit.particles(p.level(), ParticleTypes.ANGRY_VILLAGER, p.position().add(0, 1, 0), 2, 0.3, 0);
			if (t >= ticks) Morphs.convert(p, into, keepLook(s));
		};
	}

	/** Look-related data worth carrying over a conversion (baby-ness, equipment, name...). */
	static CompoundTag keepLook(LivingEntity s) {
		CompoundTag full = Morphs.capture(s).tag();
		CompoundTag keep = new CompoundTag();
		for (String k : new String[]{"IsBaby", "Age", "equipment", "CustomName", "CustomNameVisible", "VillagerData", "drop_chances"}) {
			if (full.contains(k)) keep.put(k, full.get(k));
		}
		return keep;
	}

	// ------------------------------------------------------------------ skeletons

	private static void skeletons() {
		for (EntityType<?> type : List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.BOGGED, EntityType.PARCHED)) {
			MobAbility.Builder b = MobAbility.builder()
				.help("Right click: shoot an arrow")
				.secondary(Hostile::skeletonShot);
			if (type == EntityType.SKELETON) {
				b.help("Freeze in powder snow and you become a Stray");
				b.tick(convertAfter("freezing", p -> p.isInPowderSnow && p.wasInPowderSnow, 140, EntityType.STRAY));
			}
			register(type, b.build());
		}
		register(EntityType.WITHER_SKELETON, MobAbility.builder()
			.help("Your hits give Wither")
			.onHit((p, s, t) -> Kit.effect(t, MobEffects.WITHER, 200, 0, p))
			.build());
	}

	private static void skeletonShot(ServerPlayer p, LivingEntity s, HitResult hit) {
		if (!(s instanceof AbstractSkeleton skeleton) || !Kit.cd(p, "bow", 20)) return;
		ItemStack bow = s.getMainHandItem().isEmpty() ? new ItemStack(Items.BOW) : s.getMainHandItem();
		AbstractArrow arrow = ((AbstractSkeletonInvoker) skeleton).mobmorph$getArrow(new ItemStack(Items.ARROW), 1.0F, bow);
		arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
		Kit.shoot(p, arrow, 1.6F, 14 - p.level().getDifficulty().getId() * 4);
		Kit.sound(p, SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (p.getRandom().nextFloat() * 0.4F + 0.8F));
		p.swing(InteractionHand.MAIN_HAND, true);
	}

	// ------------------------------------------------------------------ creeper

	private static void creeper() {
		register(EntityType.CREEPER, MobAbility.builder()
			.help("Right click: light your fuse (again to stop)  |  Lightning charges you")
			.secondary((p, s, hit) -> {
				var rt = Morphs.runtime(p);
				if (rt.getInt("fuse") > 0) {
					rt.setInt("fuse", 0);
					Morphs.updateTag(p, t -> t.putBoolean("ignited", false));
					return;
				}
				CompoundTag tag = Morphs.capture(s).tag();
				rt.setInt("fuse", Math.max(1, tag.getShortOr("Fuse", (short) 30)));
				Morphs.updateTag(p, t -> t.putBoolean("ignited", true));
				Kit.sound(p, SoundEvents.CREEPER_PRIMED, 1.0F, 0.5F);
			})
			.tick((p, s) -> {
				var rt = Morphs.runtime(p);
				int fuse = rt.getInt("fuse");
				if (fuse <= 0) return;
				rt.setInt("fuse", fuse - 1);
				if (fuse == 1) {
					CompoundTag tag = Morphs.capture(s).tag();
					float radius = tag.getByteOr("ExplosionRadius", (byte) 3) * (tag.getBooleanOr("powered", false) ? 2.0F : 1.0F);
					ServerLevel level = p.level();
					level.explode(p, p.getX(), p.getY(), p.getZ(), radius, Level.ExplosionInteraction.MOB);
					// A creeper doesn't survive its own explosion.
					p.hurtServer(level, p.damageSources().explosion(p, p), Float.MAX_VALUE);
				}
			})
			.onDamage((p, s, src, amt) -> {
				if (src.is(net.minecraft.world.damagesource.DamageTypes.LIGHTNING_BOLT)) {
					Morphs.updateTag(p, t -> t.putBoolean("powered", true));
					p.clearFire();
					return false;
				}
				return true;
			})
			.build());
	}

	// ------------------------------------------------------------------ spiders

	private static void spiders() {
		MobAbility.Use pounce = (p, s, hit) -> {
			if (!p.onGround() || !Kit.cd(p, "pounce", 20)) return;
			Vec3 dir = Kit.look(p).multiply(1, 0, 1).normalize();
			Kit.push(p, new Vec3(dir.x * 0.6, 0.45, dir.z * 0.6));
		};
		register(EntityType.SPIDER, MobAbility.builder().help("Climb walls  |  Right click: pounce  |  Cobwebs don't slow you").secondary(pounce).build());
		register(EntityType.CAVE_SPIDER, MobAbility.builder()
			.help("Climb walls  |  Right click: pounce  |  Your bites poison")
			.secondary(pounce)
			.onHit((p, s, t) -> {
				int secs = switch (p.level().getDifficulty()) { case NORMAL -> 7; case HARD -> 15; default -> 0; };
				if (secs > 0) Kit.effect(t, MobEffects.POISON, secs * 20, 0, p);
			})
			.build());
	}

	// ------------------------------------------------------------------ enderman

	private static void enderman() {
		register(EntityType.ENDERMAN, MobAbility.builder()
			.help("Left click a block: pick it up / place it  |  Right click: teleport (sneak: to where you look)  |  Get stared at and you get angry")
			.primary(true, false, false, (p, s, hit) -> {
				if (!(s instanceof EnderMan ender) || !(hit instanceof BlockHitResult bhr) || !Kit.cd(p, "grab", 5)) return;
				ServerLevel level = p.level();
				BlockState carried = ender.getCarriedBlock();
				if (carried == null) {
					BlockPos pos = bhr.getBlockPos();
					BlockState state = level.getBlockState(pos);
					if (!state.is(BlockTags.ENDERMAN_HOLDABLE) || !Kit.griefing(level) || !p.mayInteract(level, pos)) return;
					level.removeBlock(pos, false);
					level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.BLOCK_DESTROY, pos, net.minecraft.world.level.gameevent.GameEvent.Context.of(p, state));
					ender.setCarriedBlock(Block.updateFromNeighbourShapes(state, level, pos));
					Morphs.resyncFromShadow(p);
				} else {
					BlockPos pos = bhr.getBlockPos().relative(bhr.getDirection());
					if (!level.getBlockState(pos).canBeReplaced() || !p.mayInteract(level, pos)) return;
					BlockState place = Block.updateFromNeighbourShapes(carried, level, pos);
					if (!place.canSurvive(level, pos)) return;
					level.setBlock(pos, place, Block.UPDATE_ALL);
					level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE, pos, net.minecraft.world.level.gameevent.GameEvent.Context.of(p, place));
					ender.setCarriedBlock(null);
					Morphs.resyncFromShadow(p);
				}
			})
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "tp", 10)) return;
				if (p.isShiftKeyDown()) {
					BlockHitResult target = dev.mobmorph.Hits.block(p, 64, false);
					if (target.getType() == HitResult.Type.BLOCK) {
						BlockPos above = target.getBlockPos().relative(target.getDirection());
						teleport(p, above.getX() + 0.5, above.getY(), above.getZ() + 0.5);
						return;
					}
				}
				randomTeleport(p, 32);
			})
			.onDamage((p, s, src, amt) -> {
				// Endermen can't be hit by projectiles: they teleport away instead.
				if (src.is(DamageTypeTags.IS_PROJECTILE)) {
					for (int i = 0; i < 64 && !randomTeleport(p, 32); i++) {}
					return false;
				}
				if (src.is(net.minecraft.world.damagesource.DamageTypes.DROWN) || p.isInWaterOrRain() && p.getRandom().nextInt(3) == 0) {
					randomTeleport(p, 32);
				}
				return true;
			})
			.tick(Hostile::endermanStare)
			.onUnmorph((p, s) -> {
				if (s instanceof EnderMan ender && ender.getCarriedBlock() != null) {
					Block.popResource(p.level(), p.blockPosition(), new ItemStack(ender.getCarriedBlock().getBlock()));
				}
			})
			.build());
	}

	static boolean randomTeleport(ServerPlayer p, double range) {
		double x = p.getX() + (p.getRandom().nextDouble() - 0.5) * range * 2;
		double y = p.getY() + (p.getRandom().nextInt((int) range * 2) - range);
		double z = p.getZ() + (p.getRandom().nextDouble() - 0.5) * range * 2;
		return teleport(p, x, y, z);
	}

	static boolean teleport(ServerPlayer p, double x, double y, double z) {
		ServerLevel level = p.level();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
		while (pos.getY() > level.getMinY() && !level.getBlockState(pos).blocksMotion()) pos.move(Direction.DOWN);
		BlockState below = level.getBlockState(pos);
		if (!below.blocksMotion() || below.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) return false;
		Vec3 from = p.position();
		if (!p.randomTeleport(x, pos.getY() + 1, z, true)) return false;
		level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.TELEPORT, from, net.minecraft.world.level.gameevent.GameEvent.Context.of(p));
		level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
		Kit.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
		return true;
	}

	/** Someone looking an enderman in the eyes makes it angry: creepy face, strength, speed, and you see them glowing. */
	private static void endermanStare(ServerPlayer p, LivingEntity s) {
		var rt = Morphs.runtime(p);
		int angry = rt.getInt("angry");
		if (p.tickCount % 5 == 0) {
			for (ServerPlayer other : p.level().players()) {
				if (other == p || other.isSpectator() || other.distanceToSqr(p) > 64 * 64) continue;
				if (!LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM.test(other)) continue;
				if (!s.isLookingAtMe(other, 0.025, true, false, p.getEyeY())) continue;
				if (angry <= 0) {
					Kit.sound(p, SoundEvents.ENDERMAN_STARE, 2.5F, 1.0F);
					Morphs.animate(p, Morphs.ANIM_CREEPY, 1);
					Kit.tell(p, other.getName().getString() + " looked at you!");
				}
				angry = 600;
				rt.setInt("angry", angry);
				Morphs.animate(p, Morphs.ANIM_GLOW_FOR_SELF, other.getId());
				Kit.selfEffect(p, MobEffects.STRENGTH, 40, 1);
				Kit.selfEffect(p, MobEffects.SPEED, 40, 1);
			}
		}
		if (angry > 0) {
			rt.setInt("angry", angry - 1);
			if (angry % 20 == 0) {
				Kit.selfEffect(p, MobEffects.STRENGTH, 40, 1);
				Kit.selfEffect(p, MobEffects.SPEED, 40, 1);
			}
			if (angry == 1) Morphs.animate(p, Morphs.ANIM_CREEPY, 0);
		}
	}

	// ------------------------------------------------------------------ silverfish

	private static void silverfish() {
		register(EntityType.SILVERFISH, MobAbility.builder()
			.help("Right click stone: hide in it (infest)  |  When hurt, your friends burst out of nearby infested blocks")
			.secondary((p, s, hit) -> {
				BlockPos pos = Kit.blockPos(hit);
				if (pos == null || !Kit.griefing(p.level())) return;
				BlockState state = p.level().getBlockState(pos);
				if (!InfestedBlock.isCompatibleHostBlock(state)) return;
				p.level().setBlock(pos, InfestedBlock.infestedStateByHost(state), Block.UPDATE_ALL);
				Kit.particles(p.level(), ParticleTypes.POOF, Vec3.atCenterOf(pos), 10, 0.5, 0.02);
			})
			.onDamage((p, s, src, amt) -> {
				if (src.getEntity() == null || !Kit.griefing(p.level()) || !Kit.cd(p, "friends", 20)) return true;
				BlockPos c = p.blockPosition();
				ServerLevel level = p.level();
				for (BlockPos pos : BlockPos.betweenClosed(c.offset(-10, -5, -10), c.offset(10, 5, 10))) {
					if (level.getBlockState(pos).getBlock() instanceof InfestedBlock) level.destroyBlock(pos, true, p);
				}
				return true;
			})
			.build());
	}

	// ------------------------------------------------------------------ slimes

	private static void slimes() {
		for (EntityType<?> type : List.of(EntityType.SLIME, EntityType.MAGMA_CUBE)) {
			register(type, MobAbility.builder()
				.help("You can only hop  |  When you die big, you split into smaller slimes")
				.onDeath((p, s, src, amt) -> {
					if (!(s instanceof Slime slime) || slime.getSize() <= 1 || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
					int size = slime.getSize() / 2;
					CompoundTag tag = Morphs.capture(s).tag();
					tag.putInt("Size", size - 1);
					Morphs.morph(p, new MorphData(type, tag));
					p.setHealth(p.getMaxHealth());
					ServerLevel level = p.level();
					int extra = 1 + p.getRandom().nextInt(3);
					for (int i = 0; i < extra; i++) {
						Entity e = type.create(level, EntitySpawnReason.TRIGGERED);
						if (e instanceof Slime small) {
							small.setSize(size, true);
							small.snapTo(p.getX() + (i % 2 - 0.5) * size * 0.5, p.getY() + 0.5, p.getZ() + (i / 2 - 0.5) * size * 0.5, p.getRandom().nextFloat() * 360F, 0);
							level.addFreshEntity(small);
						}
					}
					Kit.sound(p, type == EntityType.SLIME ? SoundEvents.SLIME_DEATH : SoundEvents.MAGMA_CUBE_DEATH, 1.0F, 1.0F);
					return false;
				})
				.build());
		}
	}

	// ------------------------------------------------------------------ nether shooters

	private static void blaze() {
		register(EntityType.BLAZE, MobAbility.builder()
			.help("Fly  |  Right click: shoot a burst of 3 fireballs  |  Water hurts")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "blaze", 60)) return;
				for (int i = 0; i < 3; i++) {
					Kit.later(p, i * 6, () -> {
						Vec3 dir = Kit.look(p);
						double spread = Math.sqrt(Math.sqrt(8)) * 0.5;
						Vec3 v = new Vec3(p.getRandom().triangle(dir.x, 0.05 * spread), dir.y, p.getRandom().triangle(dir.z, 0.05 * spread));
						Kit.launch(p, new SmallFireball(p.level(), p, v.normalize()), 1.2);
						p.level().levelEvent(null, 1018, p.blockPosition(), 0);
					});
				}
			})
			.build());
	}

	private static void ghast() {
		register(EntityType.GHAST, MobAbility.builder()
			.help("Fly  |  Right click: shoot an exploding fireball")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "ghast", 40)) return;
				p.level().levelEvent(null, 1015, p.blockPosition(), 0);
				Morphs.animate(p, Morphs.ANIM_GHAST_CHARGE, 1);
				Kit.later(p, 10, () -> {
					int power = s instanceof net.minecraft.world.entity.monster.Ghast g ? g.getExplosionPower() : 1;
					Kit.launch(p, new LargeFireball(p.level(), p, Kit.look(p), power), 2.0);
					p.level().levelEvent(null, 1016, p.blockPosition(), 0);
					Morphs.animate(p, Morphs.ANIM_GHAST_CHARGE, 0);
				});
			})
			.build());
	}

	// ------------------------------------------------------------------ witch

	private static void witch() {
		register(EntityType.WITCH, MobAbility.builder()
			.help("Right click: throw a potion  |  Sneak + right click: drink a potion  |  Magic barely hurts you")
			.secondary((p, s, hit) -> {
				if (p.isShiftKeyDown()) {
					if (!Kit.cd(p, "drink", 60)) return;
					var potion = p.isOnFire() && !p.hasEffect(MobEffects.FIRE_RESISTANCE) ? Potions.FIRE_RESISTANCE
						: p.isUnderWater() && !p.hasEffect(MobEffects.WATER_BREATHING) ? Potions.WATER_BREATHING
						: p.getHealth() < p.getMaxHealth() ? Potions.HEALING
						: Potions.SWIFTNESS;
					Morphs.animate(p, Morphs.ANIM_DRINKING, 1);
					Kit.sound(p, SoundEvents.WITCH_DRINK, 1.0F, 0.8F + p.getRandom().nextFloat() * 0.4F);
					Kit.later(p, 32, () -> {
						Morphs.animate(p, Morphs.ANIM_DRINKING, 0);
						new PotionContents(potion).forEachEffect(e -> p.addEffect(e), 1.0F);
					});
					return;
				}
				if (!Kit.cd(p, "throw", 60)) return;
				LivingEntity target = Kit.aimed(p, 16, false);
				var potion = Potions.HARMING;
				if (target != null) {
					if (target.isInvertedHealAndHarm()) potion = Potions.HEALING;
					else if (p.distanceTo(target) >= 8 && !target.hasEffect(MobEffects.SLOWNESS)) potion = Potions.SLOWNESS;
					else if (target.getHealth() >= 8 && !target.hasEffect(MobEffects.POISON)) potion = Potions.POISON;
					else if (p.distanceTo(target) <= 3 && !target.hasEffect(MobEffects.WEAKNESS) && p.getRandom().nextFloat() < 0.25F) potion = Potions.WEAKNESS;
				}
				ThrownSplashPotion thrown = new ThrownSplashPotion(p.level(), p, PotionContents.createItemStack(Items.SPLASH_POTION, potion));
				thrown.setXRot(thrown.getXRot() + 20.0F);
				Kit.shoot(p, thrown, 0.75F, 8.0F);
				Kit.sound(p, SoundEvents.WITCH_THROW, 1.0F, 0.8F + p.getRandom().nextFloat() * 0.4F);
			})
			.onDamage((p, s, src, amt) -> {
				// Witches shrug off most magic damage that isn't their own.
				if (src.getEntity() != p && src.is(DamageTypeTags.WITCH_RESISTANT_TO) && p.getRandom().nextFloat() < 0.85F) return false;
				return true;
			})
			.build());
	}

	// ------------------------------------------------------------------ illagers

	private static void illagers() {
		register(EntityType.EVOKER, MobAbility.builder()
			.help("Right click: evoker fangs (sneak: ring around you)  |  Left click air: summon vexes  |  Left click a blue sheep: wololo")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "fangs", 40)) return;
				castSpell(p, 2, SoundEvents.EVOKER_PREPARE_ATTACK);
				Kit.later(p, 20, () -> evokerFangs(p, p.isShiftKeyDown()));
			})
			.primary(false, true, true, (p, s, hit) -> {
				LivingEntity target = Kit.target(hit);
				if (target instanceof net.minecraft.world.entity.animal.sheep.Sheep sheep) {
					if (sheep.getColor() == net.minecraft.world.item.DyeColor.BLUE && Kit.cd(p, "wololo", 40)) {
						castSpell(p, 3, SoundEvents.EVOKER_PREPARE_WOLOLO);
						Kit.later(p, 40, () -> {
							if (sheep.isAlive() && sheep.getColor() == net.minecraft.world.item.DyeColor.BLUE) sheep.setColor(net.minecraft.world.item.DyeColor.RED);
						});
					}
					return;
				}
				if (target != null) {
					p.attack(target);
					return;
				}
				if (!Kit.cd(p, "vex", 340)) return;
				castSpell(p, 1, SoundEvents.EVOKER_PREPARE_SUMMON);
				Kit.later(p, 20, () -> summonVexes(p));
			})
			.build());

		register(EntityType.ILLUSIONER, MobAbility.builder()
			.help("Right click: shoot an arrow  |  Sneak + right click: blind who you look at  |  Left click air: turn invisible")
			.secondary((p, s, hit) -> {
				if (p.isShiftKeyDown()) {
					LivingEntity target = Kit.aimed(p, 32, false);
					if (target == null || !Kit.cd(p, "blind", 180)) return;
					castSpell(p, 5, SoundEvents.ILLUSIONER_PREPARE_BLINDNESS);
					Kit.later(p, 20, () -> Kit.effect(target, MobEffects.BLINDNESS, 400, 0, p));
					return;
				}
				if (!Kit.cd(p, "bow", 20)) return;
				Arrow arrow = new Arrow(p.level(), p, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
				arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
				Kit.shoot(p, arrow, 1.6F, 2.0F);
				Kit.sound(p, SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F);
			})
			.primary(false, true, false, (p, s, hit) -> {
				if (!Kit.cd(p, "mirror", 340)) return;
				castSpell(p, 4, SoundEvents.ILLUSIONER_PREPARE_MIRROR);
				Kit.later(p, 20, () -> {
					Kit.selfEffect(p, MobEffects.INVISIBILITY, 1200, 0);
					Kit.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F, 1.0F);
				});
			})
			.build());

		register(EntityType.PILLAGER, MobAbility.builder()
			.help("Right click: fire your crossbow")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "crossbow", 30)) return;
				Arrow arrow = new Arrow(p.level(), p, new ItemStack(Items.ARROW), new ItemStack(Items.CROSSBOW));
				arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
				arrow.setCritArrow(true);
				Kit.shoot(p, arrow, 3.15F, 14 - p.level().getDifficulty().getId() * 4);
				Kit.sound(p, SoundEvents.CROSSBOW_SHOOT, 1.0F, 1.0F);
			})
			.build());

		register(EntityType.VINDICATOR, MobAbility.builder()
			.help("Left click a wooden door: smash it down")
			.primary(true, false, false, (p, s, hit) -> {
				BlockPos pos = Kit.blockPos(hit);
				if (pos == null) return;
				ServerLevel level = p.level();
				BlockState state = level.getBlockState(pos);
				if (state.getBlock() instanceof DoorBlock && state.is(BlockTags.MOB_INTERACTABLE_DOORS) && Kit.griefing(level) && Kit.cd(p, "door", 20)) {
					level.levelEvent(1019, pos, 0);
					level.levelEvent(1021, pos, 0);
					level.levelEvent(2001, pos, Block.getId(state));
					level.removeBlock(pos, false);
				}
			})
			.build());

		register(EntityType.VEX, MobAbility.builder().help("Fly through walls").build());
	}

	private static void castSpell(ServerPlayer p, int spell, net.minecraft.sounds.SoundEvent sound) {
		Morphs.animate(p, Morphs.ANIM_SPELL, spell);
		Kit.sound(p, sound, 1.0F, 1.0F);
		Kit.later(p, 20, () -> Morphs.animate(p, Morphs.ANIM_SPELL, 0));
	}

	private static void evokerFangs(ServerPlayer p, boolean ring) {
		ServerLevel level = p.level();
		double minY = p.getY() - 2, maxY = p.getY() + 2;
		if (ring) {
			for (int i = 0; i < 5; i++) {
				float a = p.getYRot() * Mth.DEG_TO_RAD + i * Mth.PI * 0.4F;
				fang(p, level, p.getX() + Mth.cos(a) * 1.5, p.getZ() + Mth.sin(a) * 1.5, minY, maxY, a, 0);
			}
			for (int i = 0; i < 8; i++) {
				float a = p.getYRot() * Mth.DEG_TO_RAD + i * Mth.PI * 2.0F / 8.0F + 1.2566371F;
				fang(p, level, p.getX() + Mth.cos(a) * 2.5, p.getZ() + Mth.sin(a) * 2.5, minY, maxY, a, 3);
			}
		} else {
			float a = (p.getYRot() + 90) * Mth.DEG_TO_RAD;
			for (int i = 0; i < 16; i++) {
				double d = 1.25 * (i + 1);
				fang(p, level, p.getX() + Mth.cos(a) * d, p.getZ() + Mth.sin(a) * d, minY, maxY, a, i);
			}
		}
	}

	private static void fang(ServerPlayer p, ServerLevel level, double x, double z, double minY, double maxY, float yRot, int warmup) {
		BlockPos pos = BlockPos.containing(x, maxY, z);
		boolean found = false;
		double top = 0;
		do {
			BlockPos below = pos.below();
			BlockState state = level.getBlockState(below);
			if (state.isFaceSturdy(level, below, Direction.UP)) {
				if (!level.isEmptyBlock(pos)) {
					var shape = level.getBlockState(pos).getCollisionShape(level, pos);
					if (!shape.isEmpty()) top = shape.max(Direction.Axis.Y);
				}
				found = true;
				break;
			}
			pos = pos.below();
		} while (pos.getY() >= Mth.floor(minY) - 1);
		if (found) level.addFreshEntity(new EvokerFangs(level, x, pos.getY() + top, z, yRot, warmup, p));
	}

	private static void summonVexes(ServerPlayer p) {
		ServerLevel level = p.level();
		LivingEntity target = Kit.aimed(p, 32, false);
		for (int i = 0; i < 3; i++) {
			BlockPos pos = p.blockPosition().offset(-2 + p.getRandom().nextInt(5), 1, -2 + p.getRandom().nextInt(5));
			Vex vex = EntityType.VEX.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (vex == null) continue;
			vex.snapTo(pos, 0.0F, 0.0F);
			vex.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
			vex.setBoundOrigin(pos);
			vex.setLimitedLife(20 * (30 + p.getRandom().nextInt(90)));
			if (target != null) vex.setTarget(target);
			level.addFreshEntityWithPassengers(vex);
			level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.ENTITY_PLACE, pos, net.minecraft.world.level.gameevent.GameEvent.Context.of(p));
		}
	}

	// ------------------------------------------------------------------ ravager

	private static void ravager() {
		register(EntityType.RAVAGER, MobAbility.builder()
			.help("Right click: ROAR (knocks everything back)  |  You trample leaves and crops")
			.onHit((p, s, t) -> {
				Morphs.animate(p, 4);
				Vec3 dir = t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
				Kit.push(t, new Vec3(dir.x, 0.25, dir.z));
			})
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "roar", 100)) return;
				Morphs.animate(p, 69);
				Kit.sound(p, SoundEvents.RAVAGER_ROAR, 1.0F, 1.0F);
				for (LivingEntity e : Kit.around(p, 4.0)) {
					if (!(e instanceof net.minecraft.world.entity.monster.illager.AbstractIllager)) {
						e.hurtServer(p.level(), p.damageSources().playerAttack(p), 6.0F);
					}
					Vec3 d = e.position().subtract(p.position());
					double k = Math.max(d.lengthSqr(), 0.001);
					Kit.push(e, new Vec3(d.x / k * 4.0, 0.2, d.z / k * 4.0));
				}
				Kit.particles(p.level(), ParticleTypes.POOF, p.position().add(0, 1, 0), 40, 1.5, 0.1);
			})
			.tick((p, s) -> {
				if (!p.horizontalCollision || !Kit.griefing(p.level())) return;
				ServerLevel level = p.level();
				boolean broke = false;
				var box = p.getBoundingBox().inflate(0.2);
				for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
					if (level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) broke |= level.destroyBlock(pos, true, p);
				}
				if (!broke && p.onGround()) p.jumpFromGround();
			})
			.build());
	}

	// ------------------------------------------------------------------ guardians

	private static void guardians() {
		register(EntityType.GUARDIAN, guardian(false).build());
		register(EntityType.ELDER_GUARDIAN, guardian(true)
			.help("Every minute, nearby players get Mining Fatigue")
			.tick((p, s) -> {
				if ((p.tickCount + p.getId()) % 1200 != 0) return;
				var effect = new net.minecraft.world.effect.MobEffectInstance(MobEffects.MINING_FATIGUE, 6000, 2);
				List<ServerPlayer> hit = net.minecraft.world.effect.MobEffectUtil.addEffectToPlayersAround(p.level(), p, p.position(), 50.0, effect, 1200);
				hit.remove(p);
				for (ServerPlayer o : hit) {
					o.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(
						net.minecraft.network.protocol.game.ClientboundGameEventPacket.GUARDIAN_ELDER_EFFECT, p.isSilent() ? 0.0F : 1.0F));
				}
				p.removeEffect(MobEffects.MINING_FATIGUE);
			}).build());
	}

	private static MobAbility.Builder guardian(boolean elder) {
		int duration = elder ? 60 : 80;
		return MobAbility.builder()
			.help("Right click a mob: charge your laser (keep looking at it)  |  Attackers get spiked")
			.secondary((p, s, hit) -> {
				LivingEntity target = Kit.aimed(p, 16, false);
				if (target == null || !Kit.cd(p, "laser", duration + 20)) return;
				Morphs.animate(p, Morphs.ANIM_BEAM_TARGET, target.getId());
				Kit.sound(p, SoundEvents.GUARDIAN_ATTACK, 1.0F, 1.0F);
				var rt = Morphs.runtime(p);
				rt.setInt("laser", target.getId());
				for (int t = 1; t <= duration; t++) {
					final int tick = t;
					Kit.later(p, t, () -> {
						if (rt.getInt("laser") != target.getId()) return;
						boolean ok = target.isAlive() && p.hasLineOfSight(target) && p.distanceTo(target) <= 16;
						if (!ok) {
							rt.setInt("laser", 0);
							Morphs.animate(p, Morphs.ANIM_BEAM_TARGET, 0);
							return;
						}
						if (tick == duration) {
							float dmg = (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
							if (p.level().getDifficulty() == Difficulty.HARD) dmg += 2.0F;
							if (elder) dmg += 2.0F;
							target.hurtServer(p.level(), p.damageSources().indirectMagic(p, p), 1.0F);
							target.hurtServer(p.level(), p.damageSources().playerAttack(p), dmg);
							rt.setInt("laser", 0);
							Morphs.animate(p, Morphs.ANIM_BEAM_TARGET, 0);
						}
					});
				}
			})
			.onDamage((p, s, src, amt) -> {
				// Spikes: melee attackers get hurt back.
				if (!src.is(DamageTypeTags.AVOIDS_GUARDIAN_THORNS) && !src.is(net.minecraft.world.damagesource.DamageTypes.THORNS)
					&& src.getDirectEntity() instanceof LivingEntity attacker && attacker != p) {
					attacker.hurtServer(p.level(), p.damageSources().thorns(p), 2.0F);
				}
				return true;
			});
	}

	// ------------------------------------------------------------------ shulker

	private static void shulker() {
		register(EntityType.SHULKER, MobAbility.builder()
			.help("You can't walk  |  Right click a mob: fire a homing bullet  |  Sneak + right click: teleport")
			.onMorph((p, s) -> MorphTicker.setFrozen(p, true))
			.onUnmorph((p, s) -> MorphTicker.setFrozen(p, false))
			.secondary((p, s, hit) -> {
				if (p.isShiftKeyDown()) {
					if (!Kit.cd(p, "tp", 40)) return;
					for (int i = 0; i < 5; i++) {
						BlockPos pos = p.blockPosition().offset(8 - p.getRandom().nextInt(17), 8 - p.getRandom().nextInt(17), 8 - p.getRandom().nextInt(17));
						if (p.level().getBlockState(pos.below()).isFaceSturdy(p.level(), pos.below(), Direction.UP) && p.level().noCollision(p, p.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(p.position())))) {
							Vec3 from = p.position();
							p.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
							p.level().playSound(null, from.x, from.y, from.z, SoundEvents.SHULKER_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
							Kit.sound(p, SoundEvents.SHULKER_TELEPORT, 1.0F, 1.0F);
							break;
						}
					}
					return;
				}
				LivingEntity target = Kit.aimed(p, 16, false);
				if (target == null || !Kit.cd(p, "bullet", 20 + p.getRandom().nextInt(10) * 2)) return;
				Morphs.animate(p, Morphs.ANIM_PEEK, 100);
				Kit.sound(p, SoundEvents.SHULKER_OPEN, 1.0F, 1.0F);
				Kit.later(p, 10, () -> {
					ShulkerBullet bullet = new ShulkerBullet(p.level(), p, target, Direction.Axis.Y);
					bullet.setPos(p.getX(), p.getY() + 0.5, p.getZ());
					p.level().addFreshEntity(bullet);
					Kit.sound(p, SoundEvents.SHULKER_SHOOT, 2.0F, (p.getRandom().nextFloat() - p.getRandom().nextFloat()) * 0.2F + 1.0F);
				});
				Kit.later(p, 60, () -> {
					Morphs.animate(p, Morphs.ANIM_PEEK, 0);
					Kit.sound(p, SoundEvents.SHULKER_CLOSE, 1.0F, 1.0F);
				});
			})
			.onDamage((p, s, src, amt) -> {
				// Closed shulkers deflect arrows.
				if (src.getDirectEntity() instanceof AbstractArrow && Morphs.runtime(p).ready("bullet", Kit.now(p))) return false;
				return true;
			})
			.build());
	}

	// ------------------------------------------------------------------ breeze

	private static void breeze() {
		register(EntityType.BREEZE, MobAbility.builder()
			.help("Right click: wind charge  |  Sneak + right click: long jump  |  Projectiles bounce off you")
			.secondary((p, s, hit) -> {
				if (p.isShiftKeyDown()) {
					if (!p.onGround() || !Kit.cd(p, "jump", 40)) return;
					Morphs.pose(p, Pose.INHALING, 10);
					Kit.sound(p, SoundEvents.BREEZE_INHALE, 1.0F, 1.0F);
					Kit.later(p, 10, () -> {
						Morphs.pose(p, Pose.LONG_JUMPING, 30);
						Kit.sound(p, SoundEvents.BREEZE_JUMP, 1.0F, 1.0F);
						Vec3 dir = Kit.look(p).multiply(1, 0, 1).normalize();
						Kit.push(p, new Vec3(dir.x * 1.2, 1.2, dir.z * 1.2));
					});
					return;
				}
				if (!(s instanceof Breeze breeze) || !Kit.cd(p, "charge", 20)) return;
				Morphs.pose(p, Pose.SHOOTING, 20);
				Kit.sound(p, SoundEvents.BREEZE_INHALE, 1.0F, 1.0F);
				Kit.later(p, 10, () -> {
					BreezeWindCharge charge = new BreezeWindCharge(breeze, p.level());
					Vec3 dir = Kit.look(p);
					charge.setDeltaMovement(dir.scale(0.7));
					charge.accelerationPower = 0.1;
					Kit.launch(p, charge, 1.0);
					Kit.sound(p, SoundEvents.BREEZE_SHOOT, 1.5F, 1.0F);
				});
			})
			.onDamage((p, s, src, amt) -> !(src.is(DamageTypeTags.IS_PROJECTILE) && !(src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.AbstractWindCharge)))
			.build());
	}

	// ------------------------------------------------------------------ piglins & hoglins

	private static void piglins() {
		MobAbility.Tick zombify = (p, s) -> {
			if (!p.level().environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.PIGLINS_ZOMBIFY, p.position())) {
				Morphs.runtime(p).setInt("zombify", 0);
				return;
			}
			CompoundTag tag = Morphs.capture(s).tag();
			if (tag.getBooleanOr("IsImmuneToZombification", false)) return;
			int t = Morphs.runtime(p).incInt("zombify");
			if (t == 200) Kit.tell(p, "The overworld air is getting to you...");
			if (t >= 300) {
				EntityType<?> into = s.getType() == EntityType.HOGLIN ? EntityType.ZOGLIN : EntityType.ZOMBIFIED_PIGLIN;
				Morphs.convert(p, into, keepLook(s));
				Kit.selfEffect(p, MobEffects.NAUSEA, 200, 0);
			}
		};

		register(EntityType.PIGLIN, MobAbility.builder()
			.help("Right click with gold ingots in your off hand: barter  |  Outside the Nether you zombify after 15s")
			.secondary((p, s, hit) -> {
				ItemStack off = p.getOffhandItem();
				if (!off.is(net.minecraft.world.entity.monster.piglin.PiglinAi.BARTERING_ITEM) || !Kit.cd(p, "barter", 120)) return;
				if (!p.getAbilities().instabuild) off.shrink(1);
				Kit.sound(p, SoundEvents.PIGLIN_ADMIRING_ITEM, 1.0F, 1.0F);
				Kit.later(p, 120, () -> {
					ServerLevel level = p.level();
					var table = level.getServer().reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.PIGLIN_BARTERING);
					var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
						.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, s)
						.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.PIGLIN_BARTER);
					for (ItemStack item : table.getRandomItems(params)) {
						net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(level, p.getX(), p.getEyeY() - 0.3, p.getZ(), item);
						drop.setDeltaMovement(Kit.look(p).scale(0.3));
						drop.setDefaultPickUpDelay();
						level.addFreshEntity(drop);
					}
					Kit.sound(p, SoundEvents.PIGLIN_CELEBRATE, 1.0F, 1.0F);
				});
			})
			.tick(zombify)
			.build());
		register(EntityType.PIGLIN_BRUTE, MobAbility.builder().help("Outside the Nether you zombify after 15s").tick(zombify).build());
		register(EntityType.HOGLIN, MobAbility.builder()
			.help("Your hits toss mobs into the air  |  Outside the Nether you zombify after 15s  |  Warped fungus scares you")
			.onHit(Hostile::hoglinToss)
			.tick(zombify)
			.tick((p, s) -> {
				if (p.tickCount % 20 != 0) return;
				for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-7, -2, -7), p.blockPosition().offset(7, 2, 7))) {
					if (p.level().getBlockState(pos).is(BlockTags.HOGLIN_REPELLENTS)) {
						Kit.selfEffect(p, MobEffects.WEAKNESS, 40, 0);
						Kit.tell(p, "Something nearby smells awful...");
						break;
					}
				}
			})
			.build());
		register(EntityType.ZOGLIN, MobAbility.builder().help("Your hits toss mobs into the air").onHit(Hostile::hoglinToss).build());
	}

	private static void hoglinToss(ServerPlayer p, LivingEntity s, Entity target) {
		Morphs.animate(p, 4);
		if (!(target instanceof LivingEntity t) || s.isBaby()) return;
		double kb = Math.max(0.0, 1.0 - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
		Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
		double up = (p.getRandom().nextInt(21) - 10) * 0.01 + 0.5;
		Kit.push(t, new Vec3(d.x * kb * (p.getRandom().nextFloat() * 0.5 + 0.2), up * kb, d.z * kb * (p.getRandom().nextFloat() * 0.5 + 0.2)));
	}

	// ------------------------------------------------------------------ creaking

	private static void creaking() {
		register(EntityType.CREAKING, MobAbility.builder()
			.help("You can't move while a player is looking at you")
			.onHit((p, s, t) -> Morphs.animate(p, 4))
			.tick((p, s) -> {
				boolean watched = false;
				for (ServerPlayer o : p.level().players()) {
					if (o == p || o.isSpectator() || o.distanceToSqr(p) > 24 * 24) continue;
					if (!LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM.test(o)) continue;
					if (s.isLookingAtMe(o, 0.5, false, true, p.getEyeY(), p.getY() + 0.5 * p.getScale(), (p.getEyeY() + p.getY()) / 2.0)) {
						watched = true;
						break;
					}
				}
				var rt = Morphs.runtime(p);
				boolean was = rt.getInt("watched") == 1;
				if (watched != was) {
					rt.setInt("watched", watched ? 1 : 0);
					MorphTicker.setFrozen(p, watched);
					if (watched) Kit.sound(p, SoundEvents.CREAKING_FREEZE, 1.0F, 1.0F);
					else Kit.sound(p, SoundEvents.CREAKING_UNFREEZE, 1.0F, 1.0F);
				}
			})
			.onUnmorph((p, s) -> MorphTicker.setFrozen(p, false))
			.build());
	}

	// ------------------------------------------------------------------ warden

	private static void warden() {
		register(EntityType.WARDEN, MobAbility.builder()
			.help("You sense vibrations (moving mobs glow)  |  Right click: sonic boom (hits through walls)  |  Left click air: roar  |  Nearby players get Darkness")
			.onHit((p, s, t) -> {
				Morphs.animate(p, 4);
				Kit.sound(p, SoundEvents.WARDEN_ATTACK_IMPACT, 10.0F, 1.0F);
			})
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "boom", 60)) return;
				Morphs.animate(p, 62);
				Kit.sound(p, SoundEvents.WARDEN_SONIC_CHARGE, 3.0F, 1.0F);
				Kit.later(p, 34, () -> {
					ServerLevel level = p.level();
					Vec3 from = p.position().add(p.getAttachments().get(net.minecraft.world.entity.EntityAttachment.WARDEN_CHEST, 0, p.getYRot()));
					Vec3 dir = Kit.look(p);
					for (int i = 1; i < 16; i++) {
						Vec3 at = from.add(dir.scale(i));
						level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
					}
					Kit.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 1.0F);
					LivingEntity target = Kit.aimed(p, 15, true);
					if (target != null && target.hurtServer(level, p.damageSources().sonicBoom(p), 10.0F)) {
						double kbRes = target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
						double y = 0.5 * (1.0 - kbRes), xz = 2.5 * (1.0 - kbRes);
						Vec3 d = target.position().subtract(p.position()).normalize();
						Kit.push(target, new Vec3(d.x * xz, d.y * y, d.z * xz));
					}
				});
			})
			.primary(false, true, false, (p, s, hit) -> {
				if (!Kit.cd(p, "roar", 100)) return;
				Morphs.pose(p, Pose.ROARING, 84);
				Kit.sound(p, SoundEvents.WARDEN_ROAR, 3.0F, 1.0F);
			})
			.tick((p, s) -> {
				ServerLevel level = p.level();
				if ((p.tickCount + p.getId()) % 120 == 0) {
					var effect = new net.minecraft.world.effect.MobEffectInstance(MobEffects.DARKNESS, 260, 0, false, false);
					net.minecraft.world.effect.MobEffectUtil.addEffectToPlayersAround(level, p, p.position(), 20.0, effect, 200);
					p.removeEffect(MobEffects.DARKNESS);
				}
				if (p.tickCount % 10 != 0) return;
				// Vibrations: anything moving nearby (not sneaking) lights up for the warden.
				List<Entity> moving = level.getEntities(p, p.getBoundingBox().inflate(16), e -> {
					if (!(e instanceof LivingEntity) || e.isSteppingCarefully() || e.isSpectator()) return false;
					Vec3 v = e.getDeltaMovement();
					return v.horizontalDistanceSqr() > 1.0E-4 || Math.abs(v.y) > 0.1 || e instanceof Player pl && pl.swinging;
				});
				if (moving.isEmpty()) return;
				int[] ids = moving.stream().mapToInt(Entity::getId).toArray();
				if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, dev.mobmorph.MorphNet.Vibrations.TYPE)) {
					net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new dev.mobmorph.MorphNet.Vibrations(ids));
				}
				if (p.getRandom().nextInt(4) == 0) {
					Morphs.animate(p, 61);
					Kit.sound(p, SoundEvents.WARDEN_TENDRIL_CLICKS, 5.0F, 1.0F);
				}
			})
			.build());
	}

	// ------------------------------------------------------------------ the rest

	private static void simple() {
		register(EntityType.ENDERMITE, MobAbility.builder().help("Endermen hate you").build());
		register(EntityType.PHANTOM, MobAbility.builder()
			.help("Fly  |  Right click: swoop dive")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "swoop", 40)) return;
				Kit.sound(p, SoundEvents.PHANTOM_SWOOP, 10.0F, 0.95F + p.getRandom().nextFloat() * 0.1F);
				Kit.push(p, Kit.look(p).scale(1.6));
			})
			.build());
		register(EntityType.GIANT, MobAbility.builder().help("You are enormous").build());
	}
}
