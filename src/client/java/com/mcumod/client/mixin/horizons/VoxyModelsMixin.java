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

/** And the blocks it has to know the look of before it makes a shape are those that will be seen. */
@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.building.RenderGenerationService", remap = false)
public class VoxyModelsMixin {

	@Shadow
	@Final
	private WorldEngine world;

	@WrapOperation(method = "computeAndRequestRequiredModels(Lit/unimi/dsi/fastutil/ints/IntOpenHashSet;Lme/cortex/voxy/common/world/WorldSection;)V", at = @At(value = "INVOKE", target = "Lme/cortex/voxy/common/world/WorldSection;_unsafeGetRawDataArray()[J"))
	private long[] mcu$hidden(WorldSection piece, Operation<long[]> original) {
		return VoxyVeil.seen(world, piece, original.call(piece));
	}
}
