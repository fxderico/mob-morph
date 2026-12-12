package dev.mobmorph;

import net.minecraft.world.entity.EntityTypes;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.mobmorph.ability.Abilities;
import dev.mobmorph.ability.MobAbility;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MobMorph implements ModInitializer {
	public static final String MOD_ID = "mobmorph";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final int CLICKS_TO_MORPH = 5;
	public static final long CLICK_WINDOW_TICKS = 5 * 20;
	public static final int SNEAKS_TO_UNMORPH = 10;
	public static final long SNEAK_WINDOW_TICKS = 12 * 20;

	@Override
	public void onInitialize() {
		MorphNet.register();
		Abilities.bootstrap();

		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp) || sp.isSpectator()) {
				return InteractionResult.PASS;
			}
			// Another player right-clicked a morphed player: let that mob's interactions run (milking, riding, shearing...).
			if (entity instanceof ServerPlayer target) {
				if (hand == InteractionHand.MAIN_HAND && Morphs.isMorphed(target)) {
					LivingEntity s = Morphs.shadow(target);
					if (s != null && Abilities.get(s.getType()).interactedBy(target, s, sp, hand)) {
						return InteractionResult.SUCCESS;
					}
				}
				return InteractionResult.PASS;
			}
			if (!(entity instanceof LivingEntity living) || entity instanceof Player || entity instanceof ArmorStand) {
				return InteractionResult.PASS;
			}
			boolean menu = opensMenu(living);
			if (menu && !sp.isShiftKeyDown()) {
				return InteractionResult.PASS;
			}
			// 26.x sends one interact packet per click (always with a hit location); count main hand only.
			if (hand != InteractionHand.MAIN_HAND) {
				return menu ? InteractionResult.SUCCESS : InteractionResult.PASS;
			}
			boolean morphed = countClick(sp, living);
			return morphed || menu ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});

		ServerPlayNetworking.registerGlobalReceiver(MorphNet.Ability.TYPE, (payload, ctx) -> {
			ServerPlayer p = ctx.player();
			LivingEntity s = Morphs.shadow(p);
			if (s == null || !p.isAlive() || p.isSpectator() || !p.getMainHandItem().isEmpty()) {
				return;
			}
			MobAbility ability = Abilities.get(s.getType());
			HitResult hit = Hits.look(p, p.blockInteractionRange());
			try {
				if (payload.primary()) {
					if (ability.handlesPrimary(hit.getType())) ability.primary(p, s, hit);
				} else if (ability.hasSecondary) {
					ability.secondary(p, s, hit);
				}
			} catch (Throwable t) {
				LOGGER.error("Ability failed for {}", s.getType(), t);
			}
		});

		ServerPlayerEvents.JOIN.register(Morphs::restore);
		EntityTrackingEvents.START_TRACKING.register((tracked, viewer) -> {
			if (tracked instanceof ServerPlayer morphed && Morphs.isMorphed(morphed)) {
				Morphs.sendTo(viewer, morphed);
			}
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (Morphs.isMorphed(player)) {
				Morphs.sync(player);
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (alive && oldPlayer.getAttached(Morphs.MORPH) != null) {
				// End portal exit etc.: same player, keep the morph.
				newPlayer.setAttached(Morphs.MORPH, oldPlayer.getAttached(Morphs.MORPH));
				Morphs.restore(newPlayer);
			}
		});

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p) {
				LivingEntity s = Morphs.shadow(p);
				if (s != null) {
					return Abilities.get(s.getType()).allowDamage(p, s, source, amount);
				}
			}
			return true;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (source.getEntity() instanceof ServerPlayer attacker && source.getDirectEntity() == attacker
				&& source.is(DamageTypes.PLAYER_ATTACK) && taken > 0) {
				LivingEntity s = Morphs.shadow(attacker);
				if (s != null) {
					Abilities.get(s.getType()).onMeleeHit(attacker, s, entity);
				}
			}
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer p) {
				LivingEntity s = Morphs.shadow(p);
				if (s != null) {
					return Abilities.get(s.getType()).allowDeath(p, s, source, amount);
				}
			}
			return true;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && Morphs.isMorphed(p)) {
				MorphRuntime rt = Morphs.runtime(p);
				if (rt.bossBar != null) {
					rt.bossBar.removeAllPlayers();
					rt.bossBar = null;
				}
				p.removeAttached(Morphs.MORPH);
			}
		});

		registerCommands();
	}

	/** Mobs whose right click opens a screen or mounts them: these need sneak + right click to count. */
	public static boolean opensMenu(LivingEntity e) {
		return e instanceof AbstractVillager || e instanceof AbstractHorse || e instanceof Camel || e instanceof AbstractNautilus
			|| e instanceof HappyGhast || (e instanceof Pig pig && pig.isSaddled()) || (e instanceof Strider strider && strider.isSaddled());
	}

	/** @return true if this click completed the morph. */
	private static boolean countClick(ServerPlayer player, LivingEntity target) {
		MorphRuntime rt = Morphs.runtime(player);
		long now = player.level().getServer().getTickCount();
		if (!target.getUUID().equals(rt.clickTarget)) {
			rt.clickTarget = target.getUUID();
			rt.clickTimes.clear();
		}
		rt.clickTimes.add(now);
		rt.clickTimes.removeIf(t -> now - t > CLICK_WINDOW_TICKS);
		int count = rt.clickTimes.size();
		if (count < CLICKS_TO_MORPH) {
			if (count >= 2) {
				Morphs.notify(player, Component.translatable("mobmorph.progress", target.getType().getDescription(), count, CLICKS_TO_MORPH)
					.withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			return false;
		}
		rt.clickTimes.clear();
		rt.clickTarget = null;
		EntityType<?> type = target.getType();
		if (!Morphs.canMorphInto(player, type)) {
			Morphs.notify(player, Component.translatable("mobmorph.boss_denied", type.getDescription()).withStyle(ChatFormatting.RED));
			return true;
		}
		if (Morphs.morph(player, Morphs.capture(target))) {
			announce(player, type);
		}
		return true;
	}

	private static void announce(ServerPlayer player, EntityType<?> type) {
		player.sendSystemMessage(Component.translatable("mobmorph.morphed", type.getDescription()).withStyle(ChatFormatting.GREEN));
		String help = Abilities.get(type).help;
		if (!help.isEmpty()) {
			player.sendSystemMessage(Component.literal(help).withStyle(ChatFormatting.GRAY));
		}
		player.sendSystemMessage(Component.translatable("mobmorph.unmorph_hint").withStyle(ChatFormatting.DARK_GRAY));
	}

	/** Called from the input packet mixin each time the player presses sneak. */
	public static void onSneakPressed(ServerPlayer player) {
		if (!Morphs.isMorphed(player)) {
			return;
		}
		MorphRuntime rt = Morphs.runtime(player);
		long now = player.level().getServer().getTickCount();
		rt.sneakTimes.add(now);
		rt.sneakTimes.removeIf(t -> now - t > SNEAK_WINDOW_TICKS);
		int count = rt.sneakTimes.size();
		if (count >= SNEAKS_TO_UNMORPH) {
			rt.sneakTimes.clear();
			Morphs.unmorph(player);
			player.sendOverlayMessage(Component.translatable("mobmorph.unmorphed").withStyle(ChatFormatting.YELLOW));
		} else if (count >= 5) {
			Morphs.notify(player, Component.translatable("mobmorph.unmorph_progress", count, SNEAKS_TO_UNMORPH).withStyle(ChatFormatting.YELLOW));
		}
	}

	private static void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, env) -> {
			dispatcher.register(Commands.literal("morph")
				.requires(Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.argument("entity", ResourceArgument.resource(Registries.ENTITY_TYPE))
					.suggests(net.minecraft.commands.suggestions.SuggestSummonableEntities.suggestSummonableEntities())
					.executes(c -> morphCommand(c.getSource().getPlayerOrException(), ResourceArgument.getSummonableEntityType(c, "entity")))
					.then(Commands.argument("targets", EntityArgument.players())
						.executes(c -> {
							Holder.Reference<EntityType<?>> type = ResourceArgument.getSummonableEntityType(c, "entity");
							int n = 0;
							for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) n += morphCommand(p, type);
							return n;
						}))));
			dispatcher.register(Commands.literal("unmorph")
				.executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					if (!Morphs.isMorphed(p)) return 0;
					Morphs.unmorph(p);
					return 1;
				})
				.then(Commands.argument("targets", EntityArgument.players())
					.requires(Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS))
					.executes(c -> {
						int n = 0;
						for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
							if (Morphs.isMorphed(p)) { Morphs.unmorph(p); n++; }
						}
						return n;
					})));
			dispatcher.register(Commands.literal("morphhelp").executes(c -> {
				ServerPlayer p = c.getSource().getPlayerOrException();
				LivingEntity s = Morphs.shadow(p);
				p.sendSystemMessage(Component.translatable("mobmorph.help_general").withStyle(ChatFormatting.GOLD));
				if (s != null && !Abilities.get(s.getType()).help.isEmpty()) {
					p.sendSystemMessage(Component.literal(Abilities.get(s.getType()).help).withStyle(ChatFormatting.GRAY));
				}
				return 1;
			}));
		});
	}

	private static int morphCommand(ServerPlayer player, Holder.Reference<EntityType<?>> typeRef) {
		EntityType<?> type = typeRef.value();
		var e = type.create(player.level(), new net.minecraft.world.entity.EntitySpawnRequest(net.minecraft.world.entity.EntitySpawnReason.COMMAND, true));
		if (!(e instanceof LivingEntity living) || type == EntityTypes.PLAYER || type == EntityTypes.ARMOR_STAND || type == EntityTypes.MANNEQUIN) {
			player.sendSystemMessage(Component.translatable("mobmorph.not_living").withStyle(ChatFormatting.RED));
			return 0;
		}
		if (living instanceof net.minecraft.world.entity.Mob mob) {
			mob.finalizeSpawn(player.level(), player.level().getCurrentDifficultyAt(player.blockPosition()),
				net.minecraft.world.entity.EntitySpawnReason.COMMAND, null);
		}
		if (Morphs.morph(player, Morphs.capture(living))) {
			announce(player, type);
			return 1;
		}
		return 0;
	}
}
