package com.mcumod.client.mixin.horizons;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcumod.client.render.energy.VoxyVeil;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Voxy draws the land beyond the render distance from what it remembers of it: where a dome hides a place, its shapes are made from what one
 * sees instead ({@link VoxyVeil}).
 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.building.RenderDataFactory", remap = false)
public class VoxyShapesMixin implements VoxyVeil.Shapes {

	@Shadow
	@Final
	private WorldEngine world;

	/** The piece itself, then those beside it: a side against something full is not drawn. */
	@WrapOperation(method = {"generateMesh", "acquireNeighborData"}, at = @At(value = "INVOKE", target = "Lme/cortex/voxy/common/world/WorldSection;_unsafeGetRawDataArray()[J"))
	private long[] mcu$hidden(WorldSection piece, Operation<long[]> original) {
		return VoxyVeil.seen(world, piece, original.call(piece));
	}
}
