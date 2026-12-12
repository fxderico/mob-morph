package dev.mobmorph.ability;

import dev.mobmorph.MorphRuntime;
import dev.mobmorph.Morphs;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Small helpers shared by mob abilities. */
public final class Kit {
	private Kit() {}

	public static long now(ServerPlayer p) {
		return p.level().getServer().getTickCount();
	}

	/** @return true (and starts the cooldown) if the ability is ready; otherwise shows the remaining time. */
	public static boolean cd(ServerPlayer p, String key, int ticks) {
		MorphRuntime rt = Morphs.runtime(p);
		long now = now(p);
		if (!rt.ready(key, now)) {
			return false;
		}
		rt.cooldown(key, now, ticks);
		return true;
	}

	public static void later(ServerPlayer p, int ticks, Runnable r) {
		Morphs.runtime(p).schedule(now(p), ticks, r);
	}

	public static void sound(Entity at, SoundEvent sound, float volume, float pitch) {
		at.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	public static void sound(Entity at, Holder<SoundEvent> sound, float volume, float pitch) {
		sound(at, sound.value(), volume, pitch);
	}

	public static void particles(ServerLevel level, ParticleOptions particle, Vec3 pos, int count, double spread, double speed) {
		level.sendParticles(particle, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
	}

	public static void effect(Entity target, Holder<MobEffect> effect, int ticks, int amplifier, Entity source) {
		if (target instanceof LivingEntity l) {
			l.addEffect(new MobEffectInstance(effect, ticks, amplifier), source);
		}
	}

	public static void selfEffect(ServerPlayer p, Holder<MobEffect> effect, int ticks, int amplifier) {
		p.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, false, true));
	}

	public static Vec3 eye(ServerPlayer p) {
		return p.getEyePosition();
	}

	public static Vec3 look(ServerPlayer p) {
		return p.getViewVector(1.0F);
	}

	/** Fires a thrown/arrow-style projectile along the player's aim. */
	public static <T extends Projectile> T shoot(ServerPlayer p, T proj, float speed, float inaccuracy) {
		proj.setOwner(p);
		Vec3 eye = eye(p);
		proj.setPos(eye.x, eye.y - 0.1, eye.z);
		proj.shootFromRotation(p, p.getXRot(), p.getYRot(), 0.0F, speed, inaccuracy);
		p.level().addFreshEntity(proj);
		return proj;
	}

	/** Fires a fireball-style (accelerating) projectile from in front of the player's face. */
	public static <T extends AbstractHurtingProjectile> T launch(ServerPlayer p, T proj, double ahead) {
		proj.setOwner(p);
		Vec3 eye = eye(p);
		Vec3 dir = look(p);
		proj.setPos(eye.x + dir.x * ahead, eye.y + dir.y * ahead - 0.1, eye.z + dir.z * ahead);
		p.level().addFreshEntity(proj);
		return proj;
	}

	public static boolean griefing(ServerLevel level) {
		return level.getGameRules().get(GameRules.MOB_GRIEFING);
	}

	public static List<LivingEntity> around(ServerPlayer p, double radius) {
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius), e -> e != p && e.isAlive() && !e.isSpectator());
	}

	public static LivingEntity target(HitResult hit) {
		return hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity l ? l : null;
	}

	public static BlockPos blockPos(HitResult hit) {
		return hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
	}

	/** First living thing along the player's aim within {@code range}, ignoring blocks if {@code throughWalls}. */
	public static LivingEntity aimed(ServerPlayer p, double range, boolean throughWalls) {
		Vec3 eye = eye(p);
		Vec3 dir = look(p);
		Vec3 end = eye.add(dir.scale(range));
		double max = range * range;
		if (!throughWalls) {
			HitResult block = dev.mobmorph.Hits.block(p, range, false);
			if (block.getType() != HitResult.Type.MISS) max = block.getLocation().distanceToSqr(eye);
		}
		AABB box = p.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.5);
		EntityHitResult res = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, end, box,
			e -> e instanceof LivingEntity && e != p && !e.isSpectator() && e.isAlive(), max);
		return res != null && res.getEntity() instanceof LivingEntity l ? l : null;
	}

	public static void tell(ServerPlayer p, String text) {
		p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD), true);
	}

	public static void push(Entity e, Vec3 v) {
		e.push(v.x, v.y, v.z);
		e.hurtMarked = true;
	}
}
