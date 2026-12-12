package dev.mobmorph.ability;

import net.minecraft.world.entity.EntityTypes;
import static dev.mobmorph.ability.Abilities.register;

import dev.mobmorph.Morphs;
import dev.mobmorph.MorphTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Wither and the Ender Dragon (op-only morphs). */
final class Bosses {
	private Bosses() {}

	static void init() {
		wither();
		dragon();
	}

	private static void wither() {
		register(net.minecraft.world.entity.EntityTypes.WITHER, MobAbility.builder()
			.help("Right click: wither skull (sneak: blue skull that wrecks blocks)  |  Fly  |  You regenerate  |  Below half health arrows bounce off")
			.onMorph((p, s) -> {
				// The spawn sequence: 11 seconds of charging up, then a huge blast.
				Morphs.updateTag(p, t -> t.putInt("Invul", 220));
				MorphTicker.setFrozen(p, true);
				Kit.selfEffect(p, MobEffects.RESISTANCE, 220, 4);
				p.setHealth(p.getMaxHealth() / 3.0F);
				Morphs.runtime(p).setInt("spawning", 220);
			})
			.onUnmorph((p, s) -> MorphTicker.setFrozen(p, false))
			.tick((p, s) -> {
				var rt = Morphs.runtime(p);
				int spawning = rt.getInt("spawning");
				ServerLevel level = p.level();
				if (spawning > 0) {
					rt.setInt("spawning", spawning - 1);
					if (spawning % 10 == 0) p.heal(10.0F);
					if (spawning == 1) {
						Morphs.updateTag(p, t -> t.putInt("Invul", 0));
						MorphTicker.setFrozen(p, false);
						p.removeEffect(MobEffects.RESISTANCE);
						p.setHealth(p.getMaxHealth());
						level.explode(p, p.getX(), p.getEyeY(), p.getZ(), 7.0F, false, Level.ExplosionInteraction.MOB);
						level.globalLevelEvent(1023, p.blockPosition(), 0);
					}
					return;
				}
				if (p.tickCount % 20 == 0) p.heal(1.0F);
				int breakIn = rt.getInt("break");
				if (breakIn > 0) {
					rt.setInt("break", breakIn - 1);
					if (breakIn == 1 && Kit.griefing(level)) breakAround(p, level);
				}
			})
			.secondary((p, s, hit) -> {
				if (Morphs.runtime(p).getInt("spawning") > 0 || !Kit.cd(p, "skull", 10)) return;
				boolean blue = p.isShiftKeyDown();
				// Alternate between the three heads.
				int head = Morphs.runtime(p).incInt("head") % 3;
				Vec3 dir = Kit.look(p);
				WitherSkull skull = new WitherSkull(p.level(), p, dir);
				skull.setDangerous(blue);
				Vec3 eye = p.getEyePosition();
				double side = head == 0 ? 0 : (head == 1 ? 1.3 : -1.3);
				Vec3 right = new Vec3(-Mth.cos(p.getYRot() * Mth.DEG_TO_RAD), 0, -Mth.sin(p.getYRot() * Mth.DEG_TO_RAD));
				Vec3 pos = eye.add(0, head == 0 ? 0 : -0.5, 0).add(right.scale(side)).add(dir.scale(1.0));
				skull.setPos(pos.x, pos.y, pos.z);
				skull.setOwner(p);
				p.level().addFreshEntity(skull);
				p.level().levelEvent(null, 1024, p.blockPosition(), 0);
			})
			.onHit((p, s, t) -> Kit.effect(t, MobEffects.WITHER, 200, 1, p))
			.onDamage((p, s, src, amt) -> {
				if (Morphs.runtime(p).getInt("spawning") > 0 && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
				if (src.is(DamageTypeTags.WITHER_IMMUNE_TO) || src.getEntity() instanceof WitherBoss) return false;
				if (p.getHealth() <= p.getMaxHealth() / 2.0F && src.getDirectEntity() instanceof AbstractArrow) return false;
				if (Morphs.runtime(p).getInt("break") <= 0) Morphs.runtime(p).setInt("break", 20);
				return true;
			})
			.build());
	}

	/** After taking damage the Wither smashes the blocks around it. */
	private static void breakAround(ServerPlayer p, ServerLevel level) {
		int x = Mth.floor(p.getX()), y = Mth.floor(p.getY()), z = Mth.floor(p.getZ());
		boolean any = false;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int dy = 0; dy <= 3; dy++) {
					BlockPos pos = new BlockPos(x + dx, y + dy, z + dz);
					BlockState state = level.getBlockState(pos);
					if (WitherBoss.canDestroy(state)) any = level.destroyBlock(pos, true, p) || any;
				}
			}
		}
		if (any) level.levelEvent(null, 1022, p.blockPosition(), 0);
	}

	private static void dragon() {
		register(net.minecraft.world.entity.EntityTypes.ENDER_DRAGON, MobAbility.builder()
			.help("Fly  |  Right click: dragon fireball  |  Left click air: roar  |  You smash through blocks and fling mobs with your wings")
			.secondary((p, s, hit) -> {
				if (!Kit.cd(p, "fireball", 20)) return;
				Vec3 dir = Kit.look(p);
				DragonFireball ball = new DragonFireball(p.level(), p, dir.normalize());
				Kit.launch(p, ball, 4.0);
				p.level().levelEvent(null, 1017, p.blockPosition(), 0);
			})
			.primary(false, true, false, (p, s, hit) -> {
				if (!Kit.cd(p, "roar", 60)) return;
				Kit.sound(p, SoundEvents.ENDER_DRAGON_GROWL, 5.0F, 0.8F + p.getRandom().nextFloat() * 0.3F);
			})
			.tick((p, s) -> {
				ServerLevel level = p.level();
				if (p.tickCount % 2 != 0) return;
				AABB body = p.getBoundingBox();
				// Wings knock things away; the head bites.
				if (p.getAbilities().flying || !p.onGround()) {
					for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, body.inflate(4.0, 2.0, 4.0).move(0, -2, 0), e -> e != p && e.isAlive())) {
						if (e.hurtTime > 0) continue;
						Vec3 d = e.position().subtract(body.getCenter()).multiply(1, 0, 1);
						double len = Math.max(d.lengthSqr(), 0.1);
						Kit.push(e, new Vec3(d.x / len * 4.0, 0.2, d.z / len * 4.0));
						e.hurtServer(level, p.damageSources().playerAttack(p), 5.0F);
					}
				}
				if (!Kit.griefing(level)) return;
				boolean broke = false;
				for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(body.minX), Mth.floor(body.minY), Mth.floor(body.minZ),
						Mth.floor(body.maxX), Mth.floor(body.maxY), Mth.floor(body.maxZ))) {
					BlockState state = level.getBlockState(pos);
					if (state.isAir() || state.is(BlockTags.DRAGON_TRANSPARENT) || state.is(BlockTags.DRAGON_IMMUNE)) continue;
					broke = level.removeBlock(pos, false) || broke;
				}
				if (broke) {
					Vec3 at = body.getCenter();
					level.levelEvent(2008, BlockPos.containing(at.x + p.getRandom().nextInt(3) - 1, at.y, at.z), 0);
					Kit.particles(level, ParticleTypes.EXPLOSION, at, 1, 1.0, 0);
				}
			})
			.onDamage((p, s, src, amt) -> !src.is(DamageTypeTags.IS_FALL))
			.build());
	}
}
