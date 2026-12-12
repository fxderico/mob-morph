package dev.mobmorph.test;

import net.minecraft.world.entity.EntityTypes;
import dev.mobmorph.Morphs;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.mobmorph.ability.Kits;

@SuppressWarnings("UnstableApiUsage")
public class MorphClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			sp.getServer().runCommand("gamerule doDaylightCycle false");
			sp.getServer().runCommand("time set noon");
			sp.getServer().runCommand("gamerule doMobSpawning false");
			sp.getServer().runCommand("gamemode survival @a");
			sp.getServer().runCommand("tp @a 0 ~ 0 0 0");
			ctx.waitTicks(20);
			// Real trigger: a cow right in front of the player, 5 right clicks.
			sp.getServer().runCommand("execute at @p run summon cow ^ ^ ^2 {NoAI:1b}");
			sp.getServer().runCommand("execute as @p at @s anchored eyes facing entity @e[type=cow,limit=1,sort=nearest] eyes run tp @s ~ ~ ~ ~ ~");
			ctx.waitTicks(10);
			for (int i = 0; i < 5; i++) {
				ctx.getInput().pressKey(o -> o.keyUse);
				ctx.waitTicks(5);
			}
			ctx.waitTicks(10);
			check(ctx, sp, EntityTypes.COW, "after 5 right clicks on a cow");
			ctx.getInput().pressKey(o -> o.keyTogglePerspective);
			ctx.waitTicks(10);
			ctx.takeScreenshot("morph-cow-third-person");
			// Real unmorph: 10 sneak taps.
			for (int i = 0; i < 10; i++) {
				tapSneak(ctx);
				ctx.waitTicks(10);
			}
			ctx.waitTicks(10);
			check(ctx, sp, null, "after 10 sneak taps");
			ctx.takeScreenshot("unmorphed");
			sp.getServer().runCommand("kill @e[type=cow]");
			sp.getServer().runCommand("kill @e[type=item]");
			sp.getServer().runCommand("clear @a");

			enderman(ctx, sp);
			skeleton(ctx, sp);
			disguise(ctx, sp);
			wither(ctx, sp);
		}
	}

	/** Left click picks a block up, right click teleports. */
	private static void enderman(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getServer().runCommand("morph minecraft:enderman @p");
		sp.getServer().runCommand("tp @p 0 ~ 0 0 0");
		ctx.waitTicks(5);
		BlockPos target = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().blockPosition().offset(0, 0, 2));
		sp.getServer().runCommand("setblock " + target.getX() + " " + target.getY() + " " + target.getZ() + " minecraft:dirt");
		sp.getServer().runCommand("execute as @p at @s anchored eyes facing " + (target.getX() + 0.5) + " " + (target.getY() + 0.5) + " " + (target.getZ() + 0.5) + " run tp @s ~ ~ ~ ~ ~");
		ctx.waitTicks(10);
		check(ctx, sp, EntityTypes.ENDERMAN, "after /morph enderman");
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(10);
		String state = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			boolean gone = p.level().getBlockState(target).isAir();
			var carried = Morphs.shadow(p) instanceof EnderMan e ? e.getCarriedBlock() : null;
			var hit = dev.mobmorph.Hits.look(p, p.blockInteractionRange());
			return gone + " " + carried + " server-hit=" + hit.getType() + "@" + hit.getLocation() + " block=" + p.level().getBlockState(target) + " at " + target + " player=" + p.position() + " eye=" + p.getEyeY();
		});
		String clientHit = ctx.computeOnClient(mc -> mc.hitResult == null ? "none" : mc.hitResult.getType() + "@" + mc.hitResult.getLocation() + " hand=" + mc.player.getMainHandItem());
		if (!state.startsWith("true") || state.contains(" null ")) throw new AssertionError("Enderman didn't pick up the block: " + state + " client-hit=" + clientHit);
		ctx.getInput().pressKey(o -> o.keyTogglePerspective);
		ctx.waitTicks(10);
		ctx.takeScreenshot("enderman-holding-block");
		ctx.getInput().pressKey(o -> o.keyTogglePerspective);
		ctx.getInput().pressKey(o -> o.keyTogglePerspective);
		Vec3 before = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
		boolean moved = false;
		for (int i = 0; i < 5 && !moved; i++) {
			sp.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ ~ -60");
			ctx.waitTicks(15);
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitTicks(15);
			Vec3 after = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
			moved = after.distanceTo(before) > 1.5;
		}
		if (!moved) throw new AssertionError("Enderman right click didn't teleport");
		sp.getServer().runCommand("unmorph @p");
		ctx.waitTicks(5);
	}

	/** Skeletons come with their own bow: endless arrows, never breaks, gone when you unmorph. */
	private static void skeleton(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getServer().runCommand("clear @a");
		sp.getServer().runCommand("morph minecraft:skeleton @p");
		sp.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 -10");
		ctx.waitTicks(10);
		String held = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			ItemStack bow = p.getMainHandItem();
			return bow.is(Items.BOW) && Kits.isKit(bow) && bow.getEnchantments().isEmpty() ? "ok" : "held=" + bow + " inv=" + p.getInventory().getNonEquipmentItems();
		});
		if (!held.equals("ok")) throw new AssertionError("Skeleton morph didn't get its bow: " + held);
		for (int shot = 0; shot < 3; shot++) {
			ctx.getInput().holdKey(o -> o.keyUse);
			ctx.waitTicks(25);
			ctx.getInput().releaseKey(o -> o.keyUse);
			ctx.waitTicks(5);
		}
		String result = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			int arrows = p.level().getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class, p.getBoundingBox().inflate(80)).size();
			return arrows + " " + p.getMainHandItem().getDamageValue();
		});
		if (!result.startsWith("3 ") && !result.startsWith("2 ") || !result.endsWith(" 0")) throw new AssertionError("Bow shots/damage wrong: " + result);
		ctx.takeScreenshot("skeleton-with-bow");
		sp.getServer().runCommand("unmorph @p");
		ctx.waitTicks(5);
		boolean gone = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().getNonEquipmentItems().stream().noneMatch(Kits::isKit));
		if (!gone) throw new AssertionError("Kit bow still in inventory after unmorph");
		sp.getServer().runCommand("kill @e[type=arrow]");
	}

	/** A zombie leaves a zombie-player alone but goes for a normal player. */
	private static void disguise(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getServer().runCommand("time set midnight");
		sp.getServer().runCommand("difficulty normal");
		sp.getServer().runCommand("tp @p 0 ~ 0 0 0");
		sp.getServer().runCommand("morph minecraft:zombie @p");
		ctx.waitTicks(5);
		sp.getServer().runCommand("execute at @p run summon zombie ~ ~ ~6 {PersistenceRequired:1b}");
		ctx.waitTicks(60);
		boolean targeted = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return p.level().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(20)).stream().anyMatch(z -> z.getTarget() == p);
		});
		if (targeted) throw new AssertionError("Zombie attacked a zombie-morphed player");
		sp.getServer().runCommand("unmorph @p");
		ctx.waitTicks(60);
		boolean targetedNow = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return p.level().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(20)).stream().anyMatch(z -> z.getTarget() == p);
		});
		if (!targetedNow) throw new AssertionError("Zombie didn't go for the player after unmorphing");
		sp.getServer().runCommand("kill @e[type=zombie]");
		sp.getServer().runCommand("time set noon");
		sp.getServer().runCommand("difficulty peaceful");
		ctx.waitTicks(5);
	}

	/** Wither: spawn charge-up, second boss bar, right click fires skulls. */
	private static void wither(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getServer().runCommand("kill @e[type=item]");
		sp.getServer().runCommand("clear @a");
		sp.getServer().runCommand("gamemode creative @a");
		sp.getServer().runCommand("tp @p 0 ~ 0 0 0");
		sp.getServer().runCommand("morph minecraft:wither @p");
		ctx.waitTicks(20);
		// Wait for the spawn charge-up to finish on the server (it can lag behind the client).
		for (int i = 0; i < 600; i++) {
			boolean charging = sp.getServer().computeOnServer(s -> Morphs.runtime(s.getPlayerList().getPlayers().getFirst()).getInt("spawning") > 0);
			if (!charging) break;
			ctx.waitTick();
		}
		check(ctx, sp, EntityTypes.WITHER, "after /morph wither");
		boolean bar = sp.getServer().computeOnServer(s -> Morphs.runtime(s.getPlayerList().getPlayers().getFirst()).bossBar != null);
		if (!bar) throw new AssertionError("Wither morph has no boss bar");
		sp.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ ~ -30");
		ctx.waitTicks(5);
		ctx.getInput().pressKey(o -> o.keyUse);
		int skulls = 0;
		for (int i = 0; i < 20 && skulls == 0; i++) {
			ctx.waitTick();
			skulls = sp.getServer().computeOnServer(s -> {
				ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
				return p.level().getEntitiesOfClass(WitherSkull.class, p.getBoundingBox().inflate(30)).size();
			});
		}
		if (skulls == 0) throw new AssertionError("Wither right click fired no skull");
		ctx.getInput().pressKey(o -> o.keyTogglePerspective);
		ctx.waitTicks(10);
		ctx.takeScreenshot("wither-morph");
		sp.getServer().runCommand("unmorph @p");
		ctx.waitTicks(5);
		check(ctx, sp, null, "after /unmorph");
	}

	static void tapSneak(ClientGameTestContext ctx) {
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(o -> o.keyShift);
	}

	private static void check(ClientGameTestContext ctx, TestSingleplayerContext sp, EntityType<?> expected, String when) {
		EntityType<?> server = sp.getServer().computeOnServer(s -> {
			var d = Morphs.get(s.getPlayerList().getPlayers().getFirst());
			return d == null ? null : d.type();
		});
		EntityType<?> client = ctx.computeOnClient(mc -> {
			var d = Morphs.get(mc.player);
			return d == null ? null : d.type();
		});
		if (server != expected || client != expected) {
			throw new AssertionError("Expected morph " + expected + " " + when + " but server=" + server + " client=" + client);
		}
	}
}
