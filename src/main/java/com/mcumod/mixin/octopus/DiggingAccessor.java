package com.mcumod.mixin.octopus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which block a player is digging: the claws dig with them. */
@Mixin(ServerPlayerGameMode.class)
public interface DiggingAccessor {

	@Accessor("isDestroyingBlock")
	boolean mcu$digs();

	@Accessor("destroyPos")
	BlockPos mcu$at();

	@Accessor("destroyDirection")
	Direction mcu$side();
}
