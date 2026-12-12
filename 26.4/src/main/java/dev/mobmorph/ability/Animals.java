package dev.mobmorph.ability;

import net.minecraft.world.entity.EntityTypes;
import static dev.mobmorph.ability.Abilities.register;

import dev.mobmorph.Morphs;
import dev.mobmorph.MorphTicker;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;

/** Animals, golems, fish, villagers and the other non-hostile mobs. */
final class Animals {
	private Animals() {}

	static void init() {
		farm();
		bee();
		water();
		wild();
		golems();
		villagers();
		mounts();
		lightning();
	}

	// ------------------------------------------------------------------ farm animals

	private static void farm() {
		register(EntityTypes.COW, MobAbility.builder()
			.help("Players can milk you with a bucket  |  Right click with a bucket in your off hand: milk yourself")
			.secondary((p, s, hit) -> milkSelf(p, Items.BUCKET, Items.MILK_BUCKET, SoundEvents.COW_MILK))
			.onInteractedBy((self, s, other, hand) -> milk(self, other, hand, Items.BUCKET, Items.MILK_BUCKET, SoundEvents.COW_MILK))
			.build());

		register(EntityTypes.MOOSHROOM, MobAbility.builder()
			.help("Bucket: milk  |  Bowl: stew  |  Shears: you turn into a cow  |  Lightning swaps your color")
			.secondary((p, s, hit) -> {
				if (!milkSelf(p, Items.BUCKET, Items.MILK_BUCKET, SoundEvents.COW_MILK)) milkSelf(p, Items.BOWL, Items.MUSHROOM_STEW, SoundEvents.MOOSHROOM_MILK);
			})
			.onInteractedBy((self, s, other, hand) -> {
				if (milk(self, other, hand, Items.BUCKET, Items.MILK_BUCKET, SoundEvents.COW_MILK)) return true;
				if (milk(self, other, hand, Items.BOWL, Items.MUSHROOM_STEW, SoundEvents.MOOSHROOM_MILK)) return true;
				ItemStack held = other.getItemInHand(hand);
				if (held.is(Items.SHEARS) && s instanceof MushroomCow cow) {
					held.hurtAndBreak(1, other, hand);
					Kit.sound(self, SoundEvents.MOOSHROOM_SHEAR, 1.0F, 1.0F);
					self.level().sendParticles(ParticleTypes.EXPLOSION, self.getX(), self.getY(0.5), self.getZ(), 1, 0, 0, 0, 0);
					Block mushroom = cow.getVariant() == MushroomCow.Variant.BROWN ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM;
					for (int i = 0; i < 5; i++) s.spawnAtLocation(self.level(), new ItemStack(mushroom));
					Morphs.convert(self, EntityTypes.COW, Hostile.keepLook(s));
					return true;
				}
				return false;
			})
			.build());

		register(EntityTypes.SHEEP, MobAbility.builder()
			.help("Left click grass: eat it (wool grows back)  |  Players can shear you  |  Right click with shears in your off hand: shear yourself")
			.primary(true, false, false, (p, s, hit) -> {
				BlockPos pos = Kit.blockPos(hit);
				if (pos == null || !Kit.cd(p, "graze", 40)) return;
				ServerLevel level = p.level();
				BlockState state = level.getBlockState(pos);
				boolean grass = state.is(Blocks.GRASS_BLOCK);
				boolean tall = state.is(Blocks.SHORT_GRASS) || state.is(Blocks.SHORT_DRY_GRASS) || state.is(Blocks.TALL_DRY_GRASS);
				if (!grass && !tall) return;
				Morphs.animate(p, 10);
				Kit.later(p, 30, () -> {
					if (Kit.griefing(level)) {
						if (grass) {
							level.levelEvent(2001, pos, Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
							level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
						} else {
							level.destroyBlock(pos, false);
						}
					}
					Morphs.updateTag(p, t -> t.putBoolean("Sheared", false));
					p.getFoodData().eat(2, 0.3F);
					p.heal(1.0F);
				});
			})
			.secondary((p, s, hit) -> {
				ItemStack off = p.getOffhandItem();
				if (off.is(Items.SHEARS) && shear(p, s)) off.hurtAndBreak(1, p, InteractionHand.OFF_HAND);
			})
			.onInteractedBy((self, s, other, hand) -> {
				ItemStack held = other.getItemInHand(hand);
				if (held.is(Items.SHEARS) && shear(self, s)) {
					held.hurtAndBreak(1, other, hand);
					return true;
				}
				if (held.get(net.minecraft.core.component.DataComponents.DYE) instanceof net.minecraft.world.item.DyeColor dyeColor && s instanceof Sheep sheep && sheep.getColor() != dyeColor) {
					Morphs.updateTag(self, t -> t.putByte("Color", (byte) dyeColor.getId()));
					if (!other.getAbilities().instabuild) held.shrink(1);
					Kit.sound(self, SoundEvents.DYE_USE, 1.0F, 1.0F);
					return true;
				}
				return false;
			})
			.build());

		register(EntityTypes.CHICKEN, MobAbility.builder()
			.help("You fall slowly  |  You lay eggs every few minutes")
			.onMorph((p, s) -> Morphs.runtime(p).setInt("egg", 6000 + p.getRandom().nextInt(6000)))
			.tick((p, s) -> {
				var rt = Morphs.runtime(p);
				int t = rt.getInt("egg") - 1;
				if (t > 0) {
					rt.setInt("egg", t);
					return;
				}
				rt.setInt("egg", 6000 + p.getRandom().nextInt(6000));
				if (s.isBaby() || !(s instanceof Chicken)) return;
				Kit.sound(p, SoundEvents.CHICKEN_EGG, 1.0F, (p.getRandom().nextFloat() - p.getRandom().nextFloat()) * 0.2F + 1.0F);
				s.dropFromGiftLootTable(p.level(), BuiltInLootTables.CHICKEN_LAY, s::spawnAtLocation);
			})
			.build());

		register(EntityTypes.PIG, MobAbility.builder().help("Struck by lightning you become a Zombified Piglin").build());

		register(EntityTypes.RABBIT, MobAbility.builder().help("You hop everywhere").build());

		register(EntityTypes.TURTLE, MobAbility.builder()
			.help("Sneak + right click sand: lay eggs")
			.secondary((p, s, hit) -> {
				BlockPos pos = Kit.blockPos(hit);
				if (pos == null || !p.isShiftKeyDown() || !TurtleEggBlock.onSand(p.level(), pos.above()) && !p.level().getBlockState(pos).is(BlockTags.SAND)) return;
				BlockPos egg = pos.above();
				if (!p.level().getBlockState(egg).isAir() || !Kit.cd(p, "eggs", 2400)) return;
				p.level().setBlock(egg, Blocks.TURTLE_EGG.defaultBlockState().setValue(TurtleEggBlock.EGGS, 1 + p.getRandom().nextInt(4)), Block.UPDATE_ALL);
				Kit.sound(p, SoundEvents.TURTLE_LAY_EGG, 0.3F, 0.9F + p.getRandom().nextFloat() * 0.2F);
			})
			.build());
	}

	private static boolean shear(ServerPlayer p, LivingEntity s) {
		if (!(s instanceof Sheep sheep) || sheep.isSheared() || sheep.isBaby()) return false;
		sheep.shear(p.level(), SoundSource.PLAYERS, new ItemStack(Items.SHEARS));
		Morphs.resyncFromShadow(p);
		return true;
	}

	private static boolean milk(ServerPlayer self, ServerPlayer other, InteractionHand hand, net.minecraft.world.item.Item from,
			net.minecraft.world.item.Item to, net.minecraft.sounds.SoundEvent sound) {
		ItemStack held = other.getItemInHand(hand);
		if (!held.is(from) || Morphs.shadow(self) == null || Morphs.shadow(self).isBaby()) return false;
		other.setItemInHand(hand, ItemUtils.createFilledResult(held, other, new ItemStack(to)));
		Kit.sound(self, sound, 1.0F, 1.0F);
		return true;
	}

	private static boolean milkSelf(ServerPlayer p, net.minecraft.world.item.Item from, net.minecraft.world.item.Item to, net.minecraft.sounds.SoundEvent sound) {
		ItemStack off = p.getOffhandItem();
		LivingEntity s = Morphs.shadow(p);
		if (!off.is(from) || s == null || s.isBaby() || !Kit.cd(p, "milk", 10)) return false;
		p.setItemInHand(InteractionHand.OFF_HAND, ItemUtils.createFilledResult(off, p, new ItemStack(to)));
		Kit.sound(p, sound, 1.0F, 1.0F);
		return true;
	}

	// ------------------------------------------------------------------ bee

	private static void bee() {
		register(EntityTypes.BEE, MobAbility.builder()
			.help("Fly  |  Your first sting poisons, then you die soon after  |  Right click a flower: collect nectar  |  Fly over crops with nectar to grow them  |  Right click a hive: make honey")
			.onHit((p, s, t) -> {
				if (!(s instanceof net.minecraft.world.entity.animal.bee.Bee bee) || bee.hasStung() || !(t instanceof LivingEntity lt)) return;
				int secs = switch (p.level().getDifficulty()) { case NORMAL -> 10; case HARD -> 18; default -> 0; };
				if (secs > 0) Kit.effect(lt, MobEffects.POISON, secs * 20, 0, p);
				lt.setStingerCount(lt.getStingerCount() + 1);
				Kit.sound(p, SoundEvents.BEE_STING, 1.0F, 1.0F);
				Morphs.updateTag(p, tag -> tag.putBoolean("HasStung", true));
				Kit.tell(p, "You lost your stinger...");
				int life = 1200 + p.getRandom().nextInt(1200);
				Kit.later(p, life, () -> {
					if (Morphs.isMorphedAs(p, EntityTypes.BEE) && p.isAlive()) p.hurtServer(p.level(), p.damageSources().generic(), Float.MAX_VALUE);
				});
			})
			.secondary((p, s, hit) -> {
				BlockPos pos = Kit.blockPos(hit);
				if (pos == null || !(s instanceof net.minecraft.world.entity.animal.bee.Bee bee)) return;
				ServerLevel level = p.level();
				BlockState state = level.getBlockState(pos);
				if (state.is(BlockTags.BEE_ATTRACTIVE) && !bee.hasNectar()) {
					if (!Kit.cd(p, "pollinate", 40)) return;
					Kit.sound(p, SoundEvents.BEE_POLLINATE, 1.0F, 1.0F);
					Kit.particles(level, ParticleTypes.FALLING_NECTAR, Vec3.atCenterOf(pos), 8, 0.3, 0);
					Morphs.updateTag(p, t -> t.putBoolean("HasNectar", true));
					Morphs.runtime(p).setInt("crops", 10);
				} else if (state.getBlock() instanceof BeehiveBlock && bee.hasNectar()) {
					int honey = state.getValue(BeehiveBlock.HONEY_LEVEL);
					if (honey < BeehiveBlock.MAX_HONEY_LEVELS) level.setBlock(pos, state.setValue(BeehiveBlock.HONEY_LEVEL, honey + 1), Block.UPDATE_ALL);
					Kit.sound(p, SoundEvents.BEEHIVE_ENTER, 1.0F, 1.0F);
					Morphs.updateTag(p, t -> t.putBoolean("HasNectar", false));
				}
			})
			.tick((p, s) -> {
				var rt = Morphs.runtime(p);
				if (p.tickCount % 30 != 0 || rt.getInt("crops") <= 0) return;
				ServerLevel level = p.level();
				for (int down = 1; down <= 2; down++) {
					BlockPos pos = p.blockPosition().below(down);
					BlockState st = level.getBlockState(pos);
					if (st.is(BlockTags.BEE_GROWABLES) && st.getBlock() instanceof BonemealableBlock grow && grow.isValidBonemealTarget(level, pos, st, net.minecraft.world.level.block.BonemealSource.MOB)) {
						if (st.getBlock() instanceof CropBlock crop && crop.isMaxAge(st)) continue;
						grow.performBonemeal(level, p.getRandom(), pos, st, net.minecraft.world.level.block.BonemealSource.MOB);
						level.levelEvent(2011, pos, 15);
						rt.setInt("crops", rt.getInt("crops") - 1);
						break;
					}
				}
			})
			.build());
	}

	// ------------------------------------------------------------------ water

	private static void water() {
		register(EntityTypes.DOLPHIN, MobAbility.builder()
			.help("You dry out on land  |  Swimmers near you get Dolphin's Grace")
			.tick((p, s) -> {
				if (p.tickCount % 20 != 0 || !p.isInWater()) return;
				Kit.selfEffect(p, MobEffects.DOLPHINS_GRACE, 40, 0);
				for (ServerPlayer o : p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(10), o -> o != p && o.isSwimming())) {
					o.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DOLPHINS_GRACE, 100), p);
				}
			})
			.build());

		MobAbility.Damage ink = (p, s, src, amt) -> {
			if (src.getEntity() == null || !Kit.cd(p, "ink", 20)) return true;
			boolean glow = s.getType() == EntityTypes.GLOW_SQUID;
			Kit.sound(p, glow ? SoundEvents.GLOW_SQUID_SQUIRT : SoundEvents.SQUID_SQUIRT, 1.0F, 1.0F);
			Kit.particles(p.level(), glow ? ParticleTypes.GLOW_SQUID_INK : ParticleTypes.SQUID_INK, p.position().add(0, 0.5, 0), 30, 0.4, 0.1);
			if (p.isInWater()) Kit.push(p, Kit.look(p).scale(1.2));
			return true;
		};
		register(EntityTypes.SQUID, MobAbility.builder().help("You dry out on land  |  You squirt ink when hurt").onDamage(ink).build());
		register(EntityTypes.GLOW_SQUID, MobAbility.builder().help("You dry out on land  |  You squirt glowing ink when hurt").onDamage(ink).build());

		register(EntityTypes.PUFFERFISH, MobAbility.builder()
			.help("Right click: puff up (touching you poisons)")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "puff", 20)) return;
				int state = Morphs.capture(s).tag().getIntOr("PuffState", 0);
				int next = state == 0 ? 2 : 0;
				Morphs.updateTag(p, t -> t.putInt("PuffState", next));
				Kit.sound(p, next > 0 ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.PUFFER_FISH_BLOW_OUT, 1.0F, 1.0F);
				Morphs.runtime(p).setInt("puffed", next > 0 ? 100 : 0);
			})
			.tick((p, s) -> {
				var rt = Morphs.runtime(p);
				int left = rt.getInt("puffed");
				if (left <= 0) return;
				rt.setInt("puffed", left - 1);
				if (left == 1) {
					Morphs.updateTag(p, t -> t.putInt("PuffState", 0));
					Kit.sound(p, SoundEvents.PUFFER_FISH_BLOW_OUT, 1.0F, 1.0F);
					return;
				}
				for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.3), e -> e != p && e.isAlive())) {
					if (e.getType() == EntityTypes.PUFFERFISH || e.hurtTime > 0) continue;
					if (e.hurtServer(p.level(), p.damageSources().playerAttack(p), 3.0F)) {
						e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 120, 0), p);
						Kit.sound(p, SoundEvents.PUFFER_FISH_STING, 1.0F, 1.0F);
					}
				}
			})
			.build());

		// Fish flop around helplessly on land.
		MobAbility.Tick flop = (p, s) -> {
			if (s instanceof AbstractFish && !p.isInWater() && p.onGround() && p.getRandom().nextInt(15) == 0) {
				Kit.push(p, new Vec3((p.getRandom().nextFloat() * 2 - 1) * 0.05, 0.4, (p.getRandom().nextFloat() * 2 - 1) * 0.05));
				Kit.sound(p, SoundEvents.COD_FLOP, 1.0F, 1.0F);
			}
		};
		for (EntityType<?> fish : List.of(EntityTypes.COD, EntityTypes.SALMON, EntityTypes.TROPICAL_FISH, EntityTypes.TADPOLE)) {
			register(fish, MobAbility.builder().help("You dry out and flop around on land").tick(flop).build());
		}

		register(EntityTypes.AXOLOTL, MobAbility.builder()
			.help("You dry out on land  |  When badly hurt in water you sometimes play dead and regenerate")
			.onDamage((p, s, src, amt) -> {
				if (p.isInWater() && p.getHealth() - amt < p.getMaxHealth() / 2 && p.getRandom().nextInt(3) == 0 && Kit.cd(p, "dead", 400)) {
					Kit.selfEffect(p, MobEffects.REGENERATION, 200, 0);
					Morphs.pose(p, Pose.DYING, 200);
					Morphs.runtime(p).setInt("playdead", 200);
					Kit.tell(p, "You're playing dead...");
				}
				return true;
			})
			.tick((p, s) -> {
				var rt = Morphs.runtime(p);
				int left = rt.getInt("playdead");
				if (left > 0) rt.setInt("playdead", left - 1);
			})
			.build());

		register(EntityTypes.FROG, MobAbility.builder()
			.help("Right click: tongue (eats small slimes and magma cubes)")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "tongue", 20)) return;
				LivingEntity target = Kit.aimed(p, 10, false);
				Morphs.pose(p, Pose.USING_TONGUE, 10);
				Kit.sound(p, SoundEvents.FROG_TONGUE, 2.0F, 1.0F);
				if (target == null || !(s instanceof Frog frog) || !Frog.canEat(target)) return;
				Kit.later(p, 6, () -> {
					if (!target.isAlive()) return;
					Kit.sound(p, SoundEvents.FROG_EAT, 2.0F, 1.0F);
					if (target instanceof MagmaCube) {
						var v = frog.getVariant();
						Block light = v.is(net.minecraft.world.entity.animal.frog.FrogVariants.WARM) ? Blocks.PEARLESCENT_FROGLIGHT
							: v.is(net.minecraft.world.entity.animal.frog.FrogVariants.COLD) ? Blocks.VERDANT_FROGLIGHT : Blocks.OCHRE_FROGLIGHT;
						target.spawnAtLocation(p.level(), new ItemStack(light));
					} else if (target instanceof Slime) {
						target.spawnAtLocation(p.level(), new ItemStack(Items.SLIME_BALL));
					}
					target.discard();
					p.getFoodData().eat(2, 0.2F);
				});
			})
			.build());
	}

	// ------------------------------------------------------------------ wild animals

	private static void wild() {
		register(EntityTypes.GOAT, MobAbility.builder()
			.help("Right click: lower your head and ram")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "ram", 60)) return;
				Morphs.animate(p, 58);
				boolean screaming = Morphs.capture(s).tag().getBooleanOr("IsScreamingGoat", false);
				Kit.sound(p, screaming ? SoundEvents.GOAT_SCREAMING_PREPARE_RAM : SoundEvents.GOAT_PREPARE_RAM, 1.0F, 1.0F);
				Kit.later(p, 20, () -> {
					Vec3 dir = Kit.look(p).multiply(1, 0, 1).normalize();
					Kit.push(p, dir.scale(1.4));
					for (int t = 1; t <= 10; t++) {
						Kit.later(p, t, () -> {
							if (Morphs.runtime(p).getInt("rammed") == p.tickCount) return;
							for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.5), e -> e != p && e.isAlive())) {
								Morphs.runtime(p).setInt("rammed", p.tickCount);
								float kb = e.isBlocking() ? 0.5F : 1.0F;
								e.hurtServer(p.level(), p.damageSources().playerAttack(p), 2.0F);
								double res = Math.max(0, 1.0 - e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
								Kit.push(e, new Vec3(dir.x * 2.5 * kb * res, 0.4 * kb * res, dir.z * 2.5 * kb * res));
								Kit.sound(p, screaming ? SoundEvents.GOAT_SCREAMING_RAM_IMPACT : SoundEvents.GOAT_RAM_IMPACT, 1.0F, 1.0F);
								Morphs.animate(p, 59);
								break;
							}
						});
					}
					Kit.later(p, 12, () -> Morphs.animate(p, 59));
				});
			})
			.build());

		register(EntityTypes.POLAR_BEAR, MobAbility.builder()
			.help("Right click: rear up and roar")
			.onHit((p, s, t) -> standUp(p, 20))
			.secondary((p, s, hit) -> {
				if (Kit.cd(p, "stand", 30)) standUp(p, 30);
			})
			.build());

		register(EntityTypes.FOX, MobAbility.builder()
			.help("Right click: pounce")
			.secondary((p, s, hit) -> {
				if (!p.onGround() || !Kit.cd(p, "pounce", 30)) return;
				Vec3 dir = Kit.look(p).multiply(1, 0, 1).normalize();
				Kit.push(p, new Vec3(dir.x * 0.8, 0.9, dir.z * 0.8));
				Kit.sound(p, SoundEvents.FOX_AGGRO, 1.0F, 1.0F);
			})
			.build());

		register(EntityTypes.WOLF, MobAbility.builder()
			.help("Skeletons run from you  |  Sheep, rabbits and foxes are prey  |  You shake off water")
			.tick((p, s) -> {
				var rt = Morphs.runtime(p);
				boolean wet = p.isInWaterOrRain();
				if (wet) rt.setInt("wet", 1);
				else if (rt.getInt("wet") == 1 && p.onGround()) {
					rt.setInt("wet", 0);
					Morphs.animate(p, 8);
					Kit.sound(p, SoundEvents.WOLF_SHAKE, 0.4F, 1.0F);
				}
			})
			.build());

		register(EntityTypes.CAT, MobAbility.builder().help("Creepers and phantoms are scared of you  |  No fall damage").build());
		register(EntityTypes.OCELOT, MobAbility.builder().help("Creepers are scared of you  |  No fall damage").build());

		register(EntityTypes.PANDA, MobAbility.builder()
			.help("Right click: sneeze")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "sneeze", 100)) return;
				Kit.sound(p, SoundEvents.PANDA_PRE_SNEEZE, 1.0F, 1.0F);
				Kit.later(p, 20, () -> {
					Kit.sound(p, SoundEvents.PANDA_SNEEZE, 1.0F, 1.0F);
					Vec3 nose = p.getEyePosition().add(Kit.look(p).scale(0.8));
					Kit.particles(p.level(), ParticleTypes.SNEEZE, nose, 6, 0.1, 0.05);
					for (LivingEntity e : Kit.around(p, 10)) {
						if (e instanceof net.minecraft.world.entity.animal.panda.Panda other && other.onGround()) Kit.push(other, new Vec3(0, 0.4, 0));
					}
					if (p.getRandom().nextInt(700) == 0) Block.popResource(p.level(), p.blockPosition(), new ItemStack(Items.SLIME_BALL));
				});
			})
			.build());

		register(EntityTypes.SNIFFER, MobAbility.builder()
			.help("Right click grass/dirt/moss: dig up ancient seeds")
			.secondary((p, s, hit) -> {
				BlockPos pos = Kit.blockPos(hit);
				if (pos == null || !p.level().getBlockState(pos).is(BlockTags.SNIFFER_DIGGABLE_BLOCK) || s.isBaby()) return;
				if (!Kit.cd(p, "dig", 2400)) {
					Kit.tell(p, "Your nose needs a rest");
					return;
				}
				Kit.sound(p, SoundEvents.SNIFFER_SCENTING, 1.0F, 1.0F);
				MorphTicker.setFrozen(p, true);
				for (int t = 0; t < 120; t += 10) {
					Kit.later(p, t, () -> {
						Kit.sound(p, SoundEvents.SNIFFER_DIGGING, 1.0F, 1.0F);
						p.level().levelEvent(2001, pos, Block.getId(p.level().getBlockState(pos)));
					});
				}
				Kit.later(p, 120, () -> {
					MorphTicker.setFrozen(p, false);
					s.dropFromGiftLootTable(p.level(), BuiltInLootTables.SNIFFER_DIGGING,
						(lvl, stack) -> net.minecraft.world.level.block.Block.popResource(lvl, pos.above(), stack));
					Kit.sound(p, SoundEvents.SNIFFER_DROP_SEED, 1.0F, 1.0F);
					Kit.sound(p, SoundEvents.SNIFFER_DIGGING_STOP, 1.0F, 1.0F);
				});
			})
			.build());

		register(EntityTypes.ARMADILLO, MobAbility.builder()
			.help("Sneak: roll up (much tougher)  |  You shed scutes  |  Players can brush you")
			.tick((p, s) -> {
				var rt = Morphs.runtime(p);
				boolean rolled = p.isShiftKeyDown();
				if (rolled != (rt.getInt("rolled") == 1)) {
					rt.setInt("rolled", rolled ? 1 : 0);
					Kit.sound(p, rolled ? SoundEvents.ARMADILLO_ROLL : SoundEvents.ARMADILLO_UNROLL_FINISH, 1.0F, 1.0F);
				}
				if (rolled && p.tickCount % 10 == 0) Kit.selfEffect(p, MobEffects.RESISTANCE, 20, 1);
				int scute = rt.getInt("scute");
				if (scute <= 0) rt.setInt("scute", 6000 + p.getRandom().nextInt(6000));
				else if (scute == 1) {
					rt.setInt("scute", 0);
					s.dropFromGiftLootTable(p.level(), BuiltInLootTables.ARMADILLO_SHED, s::spawnAtLocation);
					Kit.sound(p, SoundEvents.ARMADILLO_SCUTE_DROP, 1.0F, 1.0F);
				} else rt.setInt("scute", scute - 1);
			})
			.onInteractedBy((self, s, other, hand) -> {
				ItemStack held = other.getItemInHand(hand);
				if (!held.is(Items.BRUSH) || s.isBaby()) return false;
				held.hurtAndBreak(16, other, hand);
				s.spawnAtLocation(self.level(), new ItemStack(Items.ARMADILLO_SCUTE));
				Kit.sound(self, SoundEvents.ARMADILLO_BRUSH, 1.0F, 1.0F);
				return true;
			})
			.build());

		register(EntityTypes.BAT, MobAbility.builder().help("Fly").build());
		register(EntityTypes.PARROT, MobAbility.builder()
			.help("Fly  |  Slow fall  |  Cookies are deadly")
			.tick((p, s) -> {
				if (p.isUsingItem() && p.getUseItem().is(Items.COOKIE) && p.getUseItemRemainingTicks() <= 1) {
					p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 900));
					p.hurtServer(p.level(), p.damageSources().playerAttack(p), Float.MAX_VALUE);
				}
			})
			.build());
		register(EntityTypes.ALLAY, MobAbility.builder().help("Fly").build());
	}

	private static void standUp(ServerPlayer p, int ticks) {
		Morphs.animate(p, Morphs.ANIM_STANDING, 1);
		Kit.sound(p, SoundEvents.POLAR_BEAR_WARNING, 1.0F, 1.0F);
		Kit.later(p, ticks, () -> Morphs.animate(p, Morphs.ANIM_STANDING, 0));
	}

	// ------------------------------------------------------------------ golems

	private static void golems() {
		register(EntityTypes.IRON_GOLEM, MobAbility.builder()
			.help("Your hits launch mobs upward  |  Right click: offer a poppy  |  Players heal you with iron ingots  |  Monsters (except creepers) are your enemy")
			.onHit((p, s, t) -> {
				Morphs.animate(p, 4);
				Kit.sound(p, SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 1.0F);
				Kit.push(t, new Vec3(0, 0.4, 0));
			})
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "flower", 400)) return;
				Morphs.animate(p, 11);
			})
			.onInteractedBy((self, s, other, hand) -> {
				ItemStack held = other.getItemInHand(hand);
				if (!held.is(Items.IRON_INGOT) || self.getHealth() >= self.getMaxHealth()) return false;
				self.heal(25.0F);
				if (!other.getAbilities().instabuild) held.shrink(1);
				Kit.sound(self, SoundEvents.IRON_GOLEM_REPAIR, 1.0F, 1.0F + (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.2F);
				return true;
			})
			.build());

		register(EntityTypes.SNOW_GOLEM, MobAbility.builder()
			.help("Right click: throw snowballs (you also carry endless snowballs)  |  You leave snow behind you  |  Warm places and water melt you")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "snow", 5)) return;
				Kit.shoot(p, new Snowball(p.level(), p, new ItemStack(Items.SNOWBALL)), 1.6F, 12.0F);
				Kit.sound(p, SoundEvents.SNOW_GOLEM_SHOOT, 1.0F, 0.4F / (p.getRandom().nextFloat() * 0.4F + 0.8F));
			})
			.tick((p, s) -> {
				ServerLevel level = p.level();
				if (p.tickCount % 20 == 0 && level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SNOW_GOLEM_MELTS, p.position())) {
					p.hurtServer(level, p.damageSources().onFire(), 1.0F);
				}
				if (!Kit.griefing(level)) return;
				BlockState snow = Blocks.SNOW.defaultBlockState();
				for (int i = 0; i < 4; i++) {
					BlockPos pos = BlockPos.containing(p.getX() + (i % 2 * 2 - 1) * 0.25F, p.getY(), p.getZ() + (i / 2 % 2 * 2 - 1) * 0.25F);
					if (level.getBlockState(pos).isAir() && snow.canSurvive(level, pos)) {
						level.setBlockAndUpdate(pos, snow);
						level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE, pos, net.minecraft.world.level.gameevent.GameEvent.Context.of(p, snow));
					}
				}
			})
			.build());
	}

	// ------------------------------------------------------------------ villagers

	private static void villagers() {
		register(EntityTypes.VILLAGER, MobAbility.builder().help("Zombies want you  |  Lightning turns you into a witch").build());
		register(EntityTypes.WANDERING_TRADER, MobAbility.builder()
			.help("You drink an invisibility potion at night and milk in the morning")
			.tick((p, s) -> {
				if (p.tickCount % 40 != 0) return;
				boolean night = !p.level().isBrightOutside();
				var rt = Morphs.runtime(p);
				if (night && rt.getInt("invis") == 0) {
					rt.setInt("invis", 1);
					drinkThen(p, () -> Kit.selfEffect(p, MobEffects.INVISIBILITY, 20 * 60 * 10, 0), SoundEvents.WANDERING_TRADER_DRINK_POTION.value());
				} else if (!night && rt.getInt("invis") == 1) {
					rt.setInt("invis", 0);
					drinkThen(p, () -> p.removeEffect(MobEffects.INVISIBILITY), SoundEvents.WANDERING_TRADER_DRINK_MILK.value());
				}
			})
			.build());
	}

	private static void drinkThen(ServerPlayer p, Runnable after, net.minecraft.sounds.SoundEvent sound) {
		Kit.sound(p, sound, 1.0F, 1.0F);
		Kit.later(p, 32, after);
	}

	// ------------------------------------------------------------------ mounts

	/** Mobs other players can ride (they right click you; sneak to get off). */
	static final List<EntityType<?>> MOUNTS = List.of(EntityTypes.HORSE, EntityTypes.DONKEY, EntityTypes.MULE, EntityTypes.SKELETON_HORSE,
		EntityTypes.ZOMBIE_HORSE, EntityTypes.CAMEL, EntityTypes.CAMEL_HUSK, EntityTypes.LLAMA, EntityTypes.TRADER_LLAMA, EntityTypes.PIG,
		EntityTypes.STRIDER, EntityTypes.HAPPY_GHAST, EntityTypes.NAUTILUS, EntityTypes.ZOMBIE_NAUTILUS);

	public static boolean isMount(EntityType<?> type) {
		return MOUNTS.contains(type);
	}

	private static void mounts() {
		for (EntityType<?> type : MOUNTS) {
			MobAbility.Builder b = MobAbility.builder().help("Other players can ride you (they right click you)")
				.onInteractedBy((self, s, other, hand) -> {
					if (other.isShiftKeyDown() || !other.getItemInHand(hand).isEmpty() && hand == InteractionHand.MAIN_HAND && !isSaddleOk(other.getItemInHand(hand))) return false;
					int max = type == EntityTypes.HAPPY_GHAST ? 4 : type == EntityTypes.CAMEL || type == EntityTypes.CAMEL_HUSK ? 2 : 1;
					if (self.getPassengers().size() >= max || other.isPassenger()) return false;
					return other.startRiding(self, true, true);
				});
			if (type == EntityTypes.LLAMA || type == EntityTypes.TRADER_LLAMA) {
				b.help("Right click: spit");
				b.secondary((p, s, hit) -> {
					if (!(s instanceof net.minecraft.world.entity.animal.equine.Llama llama) || !Kit.cd(p, "spit", 40)) return;
					LlamaSpit spit = new LlamaSpit(p.level(), llama);
					spit.setOwner(p);
					Kit.shoot(p, spit, 1.5F, 10.0F);
					Kit.sound(p, SoundEvents.LLAMA_SPIT, 1.0F, 1.0F + (p.getRandom().nextFloat() - p.getRandom().nextFloat()) * 0.2F);
				});
			}
			if (type == EntityTypes.CAMEL || type == EntityTypes.CAMEL_HUSK) {
				b.help("Right click: dash");
				b.secondary((p, s, hit) -> {
					if (!p.onGround() || !Kit.cd(p, "dash", 55)) return;
					Vec3 dir = Kit.look(p).multiply(1, 0, 1).normalize();
					Kit.push(p, new Vec3(dir.x * 1.6, 0.5, dir.z * 1.6));
					Kit.sound(p, SoundEvents.CAMEL_DASH, 1.0F, 1.0F);
				});
			}
			if (type == EntityTypes.HORSE || type == EntityTypes.DONKEY || type == EntityTypes.MULE || type == EntityTypes.SKELETON_HORSE || type == EntityTypes.ZOMBIE_HORSE) {
				b.help("Right click: rear up");
				b.secondary((p, s, hit) -> {
					if (!Kit.cd(p, "rear", 30)) return;
					Kit.sound(p, type == EntityTypes.HORSE ? SoundEvents.HORSE_ANGRY : SoundEvents.DONKEY_ANGRY, 1.0F, 1.0F);
					Kit.push(p, new Vec3(0, 0.3, 0));
				});
			}
			if (type == EntityTypes.STRIDER) b.help("Walk on lava  |  Water hurts");
			register(type, b.build());
		}
	}

	private static boolean isSaddleOk(ItemStack held) {
		return held.is(Items.CARROT_ON_A_STICK) || held.is(Items.WARPED_FUNGUS_ON_A_STICK);
	}

	// ------------------------------------------------------------------ lightning

	/** Lightning transforms some mobs: pig -> zombified piglin, villager -> witch, mooshroom color swap. */
	private static void lightning() {
		lightningTo(EntityTypes.PIG, EntityTypes.ZOMBIFIED_PIGLIN);
		lightningTo(EntityTypes.VILLAGER, EntityTypes.WITCH);
		Abilities.extend(EntityTypes.MOOSHROOM, b -> b.onDamage((p, s, src, amt) -> {
			if (!src.is(DamageTypes.LIGHTNING_BOLT) || !Kit.cd(p, "bolt", 20)) return !src.is(DamageTypes.LIGHTNING_BOLT);
			CompoundTag tag = Morphs.capture(s).tag();
			String next = "brown".equals(tag.getStringOr("Type", "red")) ? "red" : "brown";
			Morphs.updateTag(p, t -> t.putString("Type", next));
			Kit.sound(p, SoundEvents.MOOSHROOM_CONVERT, 2.0F, 1.0F);
			p.clearFire();
			return false;
		}));
	}

	private static void lightningTo(EntityType<?> from, EntityType<?> to) {
		Abilities.extend(from, b -> b.onDamage((p, s, src, amt) -> {
			if (!src.is(DamageTypes.LIGHTNING_BOLT)) return true;
			Morphs.convert(p, to, Hostile.keepLook(s));
			p.clearFire();
			return false;
		}));
	}
}
