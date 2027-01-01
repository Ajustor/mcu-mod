package com.mcumod.mixin;

import com.mcumod.phases.symbiote.Symbiote;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bells and notes, for those who cannot stand them. */
public final class LoudBlocksMixin {

	private LoudBlocksMixin() {
	}

	@Mixin(BellBlock.class)
	public abstract static class Bell {
		@Inject(method = "attemptToRing(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z", at = @At("RETURN"))
		private void mcu$rings(net.minecraft.world.entity.Entity by, Level level, BlockPos pos, net.minecraft.core.Direction side, CallbackInfoReturnable<Boolean> cir) {
			if (cir.getReturnValueZ() && level instanceof ServerLevel server) Symbiote.noise(server, pos, true);
		}
	}

	@Mixin(NoteBlock.class)
	public abstract static class Note {
		@Inject(method = "playNote", at = @At("TAIL"))
		private void mcu$plays(net.minecraft.world.entity.Entity by, BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
			if (level instanceof ServerLevel server) Symbiote.noise(server, pos, false);
		}
	}
}
