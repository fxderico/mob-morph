package dev.mobmorph.test;

import dev.mobmorph.Morphs;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.EntityType;

@SuppressWarnings("UnstableApiUsage")
public class MorphClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getClientWorld().waitForChunksRender();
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
			check(ctx, sp, EntityType.COW, "after 5 right clicks on a cow");
			ctx.getInput().pressKey(o -> o.keyTogglePerspective);
			ctx.waitTicks(10);
			ctx.takeScreenshot("morph-cow-third-person");
			// Real unmorph: 10 jump taps.
			for (int i = 0; i < 10; i++) {
				tapJump(ctx);
				ctx.waitTicks(10);
			}
			ctx.waitTicks(10);
			check(ctx, sp, null, "after 10 jump taps");
			ctx.takeScreenshot("unmorphed");
		}
	}

	static void tapJump(ClientGameTestContext ctx) {
		ctx.getInput().holdKey(o -> o.keyJump);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(o -> o.keyJump);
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
