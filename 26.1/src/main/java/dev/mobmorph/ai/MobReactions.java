package dev.mobmorph.ai;

import dev.mobmorph.Morphs;
import dev.mobmorph.mixin.MobAccessor;
import dev.mobmorph.mixin.NearestAttackableTargetGoalAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * How real mobs treat a morphed player: as the mob it looks like.
 * Monsters leave fellow monsters alone, golems and wolves hunt what they normally hunt, prey runs from predators.
 */
public final class MobReactions {
	private MobReactions() {}

	/** True when {@code attacker} should not pick a fight with this morphed player. */
	public static boolean ignores(Mob attacker, Player player) {
		LivingEntity shadow = Morphs.shadow(player);
		if (shadow == null) return false;
		// Hit it and it hits back, whatever you look like.
		if (attacker.getLastHurtByMob() == player) return false;
		if (attacker instanceof NeutralMob neutral && attacker.level() instanceof ServerLevel sl && neutral.isAngryAt(player, sl)
			&& neutral.getPersistentAngerTarget() != null) return false;
		if (attacker instanceof Warden) return false;
		if (naturallyTargets(attacker, shadow)) return false;
		return attacker instanceof Enemy;
	}

	/** Does this mob have a goal to hunt the kind of mob the player is disguised as? */
	public static boolean naturallyTargets(Mob mob, LivingEntity shadow) {
		for (WrappedGoal wrapped : ((MobAccessor) mob).mobmorph$targetSelector().getAvailableGoals()) {
			if (wrapped.getGoal() instanceof NearestAttackableTargetGoal<?> goal) {
				Class<?> type = ((NearestAttackableTargetGoalAccessor) goal).mobmorph$targetType();
				if (!type.isAssignableFrom(Player.class) && type.isInstance(shadow)) return true;
			}
		}
		return false;
	}

	/** A morphed player disguised as {@code type} that this mob would hunt, or null. */
	public static Player findMorphTarget(Mob mob, Class<?> type, TargetingConditions conditions, AABB area) {
		if (!(mob.level() instanceof ServerLevel level)) return null;
		Player best = null;
		double bestDist = Double.MAX_VALUE;
		for (Player p : level.players()) {
			LivingEntity shadow = Morphs.shadow(p);
			if (shadow == null || !type.isInstance(shadow) || !area.contains(p.position())) continue;
			if (p.isCreative() || p.isSpectator() || !p.isAlive()) continue;
			if (!conditions.test(level, mob, shadow)) continue;
			double d = p.distanceToSqr(mob);
			if (d < bestDist) {
				bestDist = d;
				best = p;
			}
		}
		return best;
	}

	/** Shadows of morphed players inside {@code area} that are of {@code type} (used for "run away from X"). */
	@SuppressWarnings("unchecked")
	public static <T> List<T> withMorphs(List<T> found, Class<T> type, LivingEntity self, AABB area) {
		if (!(self.level() instanceof ServerLevel level)) return found;
		List<T> out = null;
		for (Player p : level.players()) {
			if (p == self || p.isSpectator() || p.isCreative()) continue;
			LivingEntity shadow = Morphs.shadow(p);
			if (shadow == null || !type.isInstance(shadow) || !area.contains(p.position())) continue;
			if (out == null) out = new ArrayList<>(found);
			out.add((T) shadow);
		}
		return out == null ? found : out;
	}
}
