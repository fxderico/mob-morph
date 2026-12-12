package dev.mobmorph.ability;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;

/**
 * Everything a specific mob can do beyond the generic traits every morph gets.
 * Left click = "primary", right click = "secondary". Both fire only with an empty main hand.
 */
public final class MobAbility {
	public static final MobAbility NONE = builder().build();

	@FunctionalInterface public interface Use { void use(ServerPlayer player, LivingEntity shadow, HitResult hit); }
	@FunctionalInterface public interface Tick { void tick(ServerPlayer player, LivingEntity shadow); }
	@FunctionalInterface public interface Hit { void hit(ServerPlayer player, LivingEntity shadow, Entity target); }
	@FunctionalInterface public interface Damage { boolean allow(ServerPlayer player, LivingEntity shadow, DamageSource source, float amount); }
	@FunctionalInterface public interface Interact { boolean interact(ServerPlayer self, LivingEntity shadow, ServerPlayer other, InteractionHand hand); }

	/** What a left click is aimed at, so the client knows when to hand the click to the ability instead of vanilla. */
	public final boolean primaryBlock, primaryAir, primaryEntity;
	public final boolean hasSecondary;
	/** Text shown when morphing, explaining the controls. */
	public final String help;

	private final Use primary, secondary;
	private final List<Tick> ticks, morphs, unmorphs;
	private final List<Hit> hits;
	private final List<Damage> damages, deaths;
	private final List<Interact> interacts;

	private MobAbility(Builder b) {
		this.primaryBlock = b.primaryBlock;
		this.primaryAir = b.primaryAir;
		this.primaryEntity = b.primaryEntity;
		this.hasSecondary = b.secondary != null;
		this.help = String.join("  |  ", b.help);
		this.primary = b.primary;
		this.secondary = b.secondary;
		this.ticks = List.copyOf(b.ticks);
		this.morphs = List.copyOf(b.morphs);
		this.unmorphs = List.copyOf(b.unmorphs);
		this.hits = List.copyOf(b.hits);
		this.damages = List.copyOf(b.damages);
		this.deaths = List.copyOf(b.deaths);
		this.interacts = List.copyOf(b.interacts);
	}

	public boolean handlesPrimary(HitResult.Type type) {
		return switch (type) {
			case BLOCK -> primaryBlock;
			case ENTITY -> primaryEntity;
			case MISS -> primaryAir;
		};
	}

	public void primary(ServerPlayer p, LivingEntity s, HitResult hit) {
		if (primary != null) primary.use(p, s, hit);
	}

	public void secondary(ServerPlayer p, LivingEntity s, HitResult hit) {
		if (secondary != null) secondary.use(p, s, hit);
	}

	public void tick(ServerPlayer p, LivingEntity s) {
		for (Tick t : ticks) t.tick(p, s);
	}

	public void onMorph(ServerPlayer p, LivingEntity s) {
		for (Tick t : morphs) t.tick(p, s);
	}

	public void onUnmorph(ServerPlayer p, LivingEntity s) {
		for (Tick t : unmorphs) t.tick(p, s);
	}

	/** After the morphed player lands a melee hit. */
	public void onMeleeHit(ServerPlayer p, LivingEntity s, Entity target) {
		for (Hit h : hits) h.hit(p, s, target);
	}

	/** @return false to cancel the damage. */
	public boolean allowDamage(ServerPlayer p, LivingEntity s, DamageSource src, float amount) {
		for (Damage d : damages) if (!d.allow(p, s, src, amount)) return false;
		return true;
	}

	/** @return false to cancel the death (the handler must have dealt with the player, e.g. split a slime). */
	public boolean allowDeath(ServerPlayer p, LivingEntity s, DamageSource src, float amount) {
		for (Damage d : deaths) if (!d.allow(p, s, src, amount)) return false;
		return true;
	}

	/** Another player right-clicked this morphed player. @return true if handled. */
	public boolean interactedBy(ServerPlayer self, LivingEntity s, ServerPlayer other, InteractionHand hand) {
		for (Interact i : interacts) if (i.interact(self, s, other, hand)) return true;
		return false;
	}

	/** A copy of this ability with more behaviour added. */
	public MobAbility with(java.util.function.Consumer<Builder> more) {
		Builder b = new Builder();
		b.primaryBlock = primaryBlock;
		b.primaryAir = primaryAir;
		b.primaryEntity = primaryEntity;
		b.primary = primary;
		b.secondary = secondary;
		if (!help.isEmpty()) b.help.add(help);
		b.ticks.addAll(ticks);
		b.morphs.addAll(morphs);
		b.unmorphs.addAll(unmorphs);
		b.hits.addAll(hits);
		b.damages.addAll(damages);
		b.deaths.addAll(deaths);
		b.interacts.addAll(interacts);
		more.accept(b);
		return b.build();
	}

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {
		private boolean primaryBlock, primaryAir, primaryEntity;
		private Use primary, secondary;
		private final List<String> help = new ArrayList<>();
		private final List<Tick> ticks = new ArrayList<>(), morphs = new ArrayList<>(), unmorphs = new ArrayList<>();
		private final List<Hit> hits = new ArrayList<>();
		private final List<Damage> damages = new ArrayList<>(), deaths = new ArrayList<>();
		private final List<Interact> interacts = new ArrayList<>();

		/** Left click handler. Flags say which targets it takes over; other left clicks stay vanilla. */
		public Builder primary(boolean onBlock, boolean onAir, boolean onEntity, Use use) {
			this.primaryBlock = onBlock;
			this.primaryAir = onAir;
			this.primaryEntity = onEntity;
			this.primary = use;
			return this;
		}

		/** Right click (on air or a block that does nothing when clicked). */
		public Builder secondary(Use use) {
			this.secondary = use;
			return this;
		}

		public Builder help(String text) {
			this.help.add(text);
			return this;
		}

		public Builder tick(Tick t) { ticks.add(t); return this; }
		public Builder onMorph(Tick t) { morphs.add(t); return this; }
		public Builder onUnmorph(Tick t) { unmorphs.add(t); return this; }
		public Builder onHit(Hit h) { hits.add(h); return this; }
		public Builder onDamage(Damage d) { damages.add(d); return this; }
		public Builder onDeath(Damage d) { deaths.add(d); return this; }
		public Builder onInteractedBy(Interact i) { interacts.add(i); return this; }

		public MobAbility build() {
			return new MobAbility(this);
		}
	}
}
