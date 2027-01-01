package com.mcumod.client.mixin;

import com.mcumod.client.render.energy.DomeVeil;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chests and signs under a dome that hides them, seen from outside. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {

	@Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
	private void mcu$veiled(BlockEntity entity, float partial, ModelFeatureRenderer.CrumblingOverlay breaking, boolean global, CallbackInfoReturnable<BlockEntityRenderState> cir) {
		if (mcu$hidden(entity.getBlockPos()) || mcu$otherHalf(entity)) cir.setReturnValue(null);
	}

	@Unique
	private static boolean mcu$hidden(BlockPos pos) {
		return DomeVeil.hides(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
	}

	/** A double chest across the edge is not cut in two: if a half of it is out of sight, so is the other. */
	@Unique
	private static boolean mcu$otherHalf(BlockEntity entity) {
		BlockState state = entity.getBlockState();
		return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE && mcu$hidden(ChestBlock.getConnectedBlockPos(entity.getBlockPos(), state));
	}
}
