package com.mcumod.client.mixin.sodium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcumod.McuMod;
import com.mcumod.client.render.energy.DomeVeil;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** As {@link com.mcumod.client.mixin.SectionOcclusionGraphMixin}, for Sodium. */
@Mixin(value = OcclusionCuller.class, remap = false)
public class SodiumOcclusionCullerMixin {

	/** From each of the six sides to each of the six. */
	@Unique
	private static final long[] MCU$OPEN = {0x3F3F3F3F3F3FL};
	@Unique
	private static boolean mcu$said;

	@ModifyExpressionValue(method = "processQueue", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/RenderSection;getVisibilityData()[J"))
	private long[] mcu$throughTheDome(long[] sides, @Local(ordinal = 0) RenderSection section) {
		if (!DomeVeil.seesThrough(SectionPos.asLong(section.getChunkX(), section.getChunkY(), section.getChunkZ()))) return sides;
		if (!mcu$said) {
			mcu$said = true;
			McuMod.LOGGER.info("Sodium looks through the domes");
		}
		return MCU$OPEN;
	}
}
