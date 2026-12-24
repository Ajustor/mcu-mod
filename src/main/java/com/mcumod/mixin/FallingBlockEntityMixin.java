package com.mcumod.mixin;

import com.mcumod.phases.phase2.world.Reflections;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The reflection of a block that falls vanishes: it would land as a real one. */
@Mixin(FallingBlockEntity.class)
public class FallingBlockEntityMixin {

	@Inject(method = "fall", at = @At("HEAD"), cancellable = true)
	private static void mcu$reflection(Level level, BlockPos pos, BlockState state, CallbackInfoReturnable<FallingBlockEntity> cir) {
		if (!Reflections.isReflection(level, pos)) return;
		level.removeBlock(pos, false);
		cir.setReturnValue(new FallingBlockEntity(EntityTypes.FALLING_BLOCK, level)); // never added to the world
	}
}
