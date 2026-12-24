package com.mcumod.mixin;

import com.mcumod.phases.phase2.world.Reflections;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A reflection stays where it is: moved, nothing would tell it from a real block. */
@Mixin(PistonBaseBlock.class)
public class PistonBaseBlockMixin {

	@Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
	private static void mcu$reflection(BlockState state, Level level, BlockPos pos, Direction push, boolean canDestroy, Direction facing,
			CallbackInfoReturnable<Boolean> cir) {
		if (!state.canBeReplaced() && Reflections.isReflection(level, pos)) cir.setReturnValue(false);
	}
}
