package dev.mobmorph.client;

import dev.mobmorph.client.mixin.LivingEntitySwingAccessor;
import dev.mobmorph.client.mixin.SwingStateAccessor;
import dev.mobmorph.MorphData;
import dev.mobmorph.MorphHolder;
import dev.mobmorph.MorphNet;
import dev.mobmorph.Morphs;
import dev.mobmorph.mixin.WalkAnimationStateAccessor;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

public final class ClientMorphs {
	/** Set while vanilla extracts the local player's own HUD/hand state, which must not be swapped. */
	public static boolean skipSwap;

	private ClientMorphs() {}

	/** Morph updates for players this client hasn't loaded yet. */
	private static final Int2ObjectOpenHashMap<Optional<MorphData>> PENDING = new Int2ObjectOpenHashMap<>();
	/** Entity id -> game time until which it glows for a warden-morphed player. */
	private static final Int2LongOpenHashMap VIBRATING = new Int2LongOpenHashMap();

	public static void receive(MorphNet.Sync payload) {
		Minecraft mc = Minecraft.getInstance();
		Entity e = mc.level == null ? null : mc.level.getEntity(payload.entityId());
		if (e instanceof Player p) {
			apply(p, payload.data());
		} else {
			PENDING.put(payload.entityId(), payload.data());
		}
	}

	public static void onEntityLoad(Entity entity) {
		if (entity instanceof Player p) {
			Optional<MorphData> d = PENDING.remove(entity.getId());
			if (d != null) {
				apply(p, d);
			}
		}
	}

	private static void apply(Player player, Optional<MorphData> data) {
		MorphHolder holder = (MorphHolder) player;
		MorphData current = holder.mobmorph$getMorph();
		MorphData next = data.orElse(null);
		if (current != null && next != null && current.type() == next.type() && holder.mobmorph$getShadow() != null) {
			// Same mob, updated data (carried block, sheared, charged...): reload in place to keep animation state.
			holder.mobmorph$setMorphKeepShadow(next);
			LivingEntity s = holder.mobmorph$getShadow();
			try (var reporter = new net.minecraft.util.ProblemReporter.ScopedCollector(dev.mobmorph.MobMorph.LOGGER)) {
				s.load(net.minecraft.world.level.storage.TagValueInput.create(reporter, player.registryAccess(), next.tag()));
			} catch (Throwable ignored) {
			}
		} else {
			holder.mobmorph$setMorph(next);
		}
		player.refreshDimensions();
	}

	public static void receiveAnim(MorphNet.Anim payload) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null && mc.level.getEntity(payload.entityId()) instanceof Player p) {
			LivingEntity s = Morphs.shadow(p);
			if (s != null) {
				try {
					if (payload.event() >= 0) s.handleEntityEvent(payload.event());
					else special(p, s, payload.event(), payload.arg());
				} catch (Throwable ignored) {
				}
			}
		}
	}

	/** Forced pose per player entity id: pose + game time it expires. */
	private static final Int2ObjectOpenHashMap<long[]> POSES = new Int2ObjectOpenHashMap<>();

	private static void special(Player p, LivingEntity s, int code, int arg) {
		Minecraft mc = Minecraft.getInstance();
		switch (code) {
			case Morphs.ANIM_CREEPY -> s.getEntityData().set(dev.mobmorph.mixin.EnderManAccessor.mobmorph$creepy(), arg != 0);
			case Morphs.ANIM_BEAM_TARGET -> ((dev.mobmorph.mixin.GuardianInvoker) s).mobmorph$setActiveAttackTarget(arg);
			case Morphs.ANIM_POSE -> POSES.put(p.getId(), new long[]{arg & 0xFF, mc.level.getGameTime() + (arg >>> 8)});
			case Morphs.ANIM_SPELL -> s.getEntityData().set(dev.mobmorph.mixin.SpellcasterAccessor.mobmorph$spell(), (byte) arg);
			case Morphs.ANIM_STANDING -> { if (s instanceof net.minecraft.world.entity.animal.polarbear.PolarBear b) b.setStanding(arg != 0); }
			case Morphs.ANIM_PEEK -> ((dev.mobmorph.mixin.ShulkerInvoker) s).mobmorph$setRawPeekAmount(arg);
			case Morphs.ANIM_DRINKING -> { if (s instanceof net.minecraft.world.entity.monster.Witch w) w.setUsingItem(arg != 0); }
			case Morphs.ANIM_GLOW_FOR_SELF -> VIBRATING.put(arg, mc.level.getGameTime() + 100);
			case Morphs.ANIM_GHAST_CHARGE -> { if (s instanceof net.minecraft.world.entity.monster.Ghast g) g.setCharging(arg != 0); }
			default -> {}
		}
	}

	private static Pose forcedPose(Player p) {
		long[] f = POSES.get(p.getId());
		Minecraft mc = Minecraft.getInstance();
		if (f == null || mc.level == null || f[1] < mc.level.getGameTime()) return null;
		return Pose.values()[(int) f[0]];
	}

	public static void receiveVibrations(MorphNet.Vibrations payload) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		long until = mc.level.getGameTime() + 40;
		for (int id : payload.entityIds()) VIBRATING.put(id, until);
	}

	public static boolean isVibrating(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && VIBRATING.getOrDefault(e.getId(), 0L) > mc.level.getGameTime();
	}

	public static void clear() {
		PENDING.clear();
		VIBRATING.clear();
		POSES.clear();
	}

	/** Advances each morph's stand-in mob so its own animations (wings, tails, particles...) run. */
	public static void tick(ClientLevel level) {
		for (Player p : level.players()) {
			LivingEntity s = Morphs.shadow(p);
			if (s == null) continue;
			copyState(p, s);
			try {
				s.tick();
			} catch (Throwable ignored) {
				// A mob's client tick touching world state it doesn't have must not crash the game.
			}
			copyState(p, s);
		}
	}

	/** Mirrors the player's position, rotation, pose and animation onto the stand-in mob. */
	public static void copyState(Player p, LivingEntity s) {
		s.xo = p.xo; s.yo = p.yo; s.zo = p.zo;
		s.xOld = p.xOld; s.yOld = p.yOld; s.zOld = p.zOld;
		s.setPos(p.getX(), p.getY(), p.getZ());
		s.yRotO = p.yRotO; s.setYRot(p.getYRot());
		s.xRotO = p.xRotO; s.setXRot(p.getXRot());
		s.yBodyRotO = p.yBodyRotO; s.yBodyRot = p.yBodyRot;
		s.yHeadRotO = p.yHeadRotO; s.yHeadRot = p.yHeadRot;
		s.setOnGround(p.onGround());
		s.setDeltaMovement(p.getDeltaMovement());
		s.setShiftKeyDown(p.isShiftKeyDown());
		s.setSprinting(p.isSprinting());
		s.setInvisible(p.isInvisible());
		s.setRemainingFireTicks(p.getRemainingFireTicks());
		((dev.mobmorph.mixin.EntityInvoker) s).mobmorph$setSharedFlag(0, p.isOnFire());
		s.setTicksFrozen(p.getTicksFrozen());
		s.hurtTime = p.hurtTime;
		s.hurtDuration = p.hurtDuration;
		s.deathTime = p.deathTime;
		if (p.isDeadOrDying()) s.setHealth(0.0F);
		else if (s.getHealth() <= 0.0F) s.setHealth(1.0F);
		SwingStateAccessor swingFrom = (SwingStateAccessor) ((LivingEntitySwingAccessor) p).mobmorph$getSwingState();
		SwingStateAccessor swingInto = (SwingStateAccessor) ((LivingEntitySwingAccessor) s).mobmorph$getSwingState();
		swingInto.mobmorph$setCurrentSwing(swingFrom.mobmorph$getCurrentSwing());
		swingInto.mobmorph$setTicks(swingFrom.mobmorph$getTicks());
		swingInto.mobmorph$setOldAnimation(swingFrom.mobmorph$getOldAnimation());
		swingInto.mobmorph$setAnimation(swingFrom.mobmorph$getAnimation());
		s.tickCount = p.tickCount;
		Pose forced = forcedPose(p);
		s.setPose(forced != null ? forced : p.getPose() == Pose.SLEEPING ? Pose.SLEEPING : p.getPose() == Pose.DYING ? Pose.DYING : Pose.STANDING);
		WalkAnimationStateAccessor from = (WalkAnimationStateAccessor) p.walkAnimation;
		WalkAnimationStateAccessor to = (WalkAnimationStateAccessor) s.walkAnimation;
		to.mobmorph$setSpeedOld(from.mobmorph$getSpeedOld());
		s.walkAnimation.setSpeed(p.walkAnimation.speed());
		to.mobmorph$setPosition(from.mobmorph$getPosition());
		if (s instanceof Mob) {
			for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				s.setItemSlot(slot, p.getItemBySlot(slot).copy());
			}
		}
	}
}
