package dev.mobmorph.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Enderman;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Enderman.class)
public interface EnderManAccessor {
	@Accessor("DATA_CREEPY")
	static EntityDataAccessor<Boolean> mobmorph$creepy() {
		throw new AssertionError();
	}
}
