package dev.mobmorph;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server-side raycasts for abilities (the server decides what the player aimed at). */
public final class Hits {
	private Hits() {}

	/** Closest block or entity along the player's view, up to {@code range} blocks. */
	public static HitResult look(Player player, double range) {
		Vec3 eye = player.getEyePosition();
		Vec3 dir = player.getViewVector(1.0F);
		Vec3 end = eye.add(dir.scale(range));
		BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		double blockDist = block.getType() == HitResult.Type.MISS ? range * range : block.getLocation().distanceToSqr(eye);
		AABB box = player.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0);
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(player, eye, end, box,
			e -> !e.isSpectator() && e.isPickable() && e != player && !player.isPassengerOfSameVehicle(e), blockDist);
		if (entity != null && entity.getLocation().distanceToSqr(eye) < blockDist) {
			return entity;
		}
		return block;
	}

	/** Block hit only, including fluids if asked. */
	public static BlockHitResult block(Player player, double range, boolean fluids) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1.0F).scale(range));
		return player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, fluids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, player));
	}

	public static Entity entityOrNull(HitResult hit) {
		return hit instanceof EntityHitResult e ? e.getEntity() : null;
	}
}
